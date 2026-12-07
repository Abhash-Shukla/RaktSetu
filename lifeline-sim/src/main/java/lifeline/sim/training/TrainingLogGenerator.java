package lifeline.sim.training;

import lifeline.core.compatibility.CompatibilityTable;
import lifeline.core.domain.*;
import lifeline.sim.model.LatentDonor;
import lifeline.sim.model.SimulationParameters;
import lifeline.sim.response.ResponseModel;
import lifeline.sim.world.World;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import java.util.random.RandomGenerator;

/**
 * Generates a separate historical outreach log (default 200,000 events) for request-conditional
 * learned ranker training (S5B per docs/PROTOCOL_ADDENDUM_1.md).
 * <p>
 * Lives strictly outside {@link lifeline.sim.world.WorldGenerator} so existing world history
 * statistics and S0-S8 evaluation results remain completely unaffected.
 */
public final class TrainingLogGenerator {

    public static final int DEFAULT_EVENT_COUNT = 200_000;

    private final SimulationParameters params;
    private final Map<BloodGroup, Double> populationFrequencies;

    public TrainingLogGenerator(
        SimulationParameters params,
        Map<BloodGroup, Double> populationFrequencies
    ) {
        this.params = Objects.requireNonNull(params, "params cannot be null");
        this.populationFrequencies = Collections.unmodifiableMap(new EnumMap<>(
            Objects.requireNonNull(populationFrequencies, "populationFrequencies cannot be null")
        ));
    }

    public TrainingLogGenerator() {
        this(SimulationParameters.loadDefault(), loadDefaultPopulationFrequencies());
    }

    /**
     * Generates a chronological outreach log of {@value #DEFAULT_EVENT_COUNT} events.
     */
    public List<TrainingLogEvent> generate(World world, ResponseModel responseModel, long seed) {
        return generate(world, responseModel, DEFAULT_EVENT_COUNT, seed);
    }

    /**
     * Generates a chronological outreach log of {@code eventCount} events from the given world
     * and evaluated response model.
     *
     * @param world         generated simulation world
     * @param responseModel evaluated response model (M1, M2, or M3)
     * @param eventCount    number of historical outreach events to simulate
     * @param seed          deterministic PRNG seed
     * @return unmodifiable chronologically ordered list of observable training events
     */
    public List<TrainingLogEvent> generate(
        World world,
        ResponseModel responseModel,
        int eventCount,
        long seed
    ) {
        Objects.requireNonNull(world, "world cannot be null");
        Objects.requireNonNull(responseModel, "responseModel cannot be null");
        if (eventCount <= 0) {
            throw new IllegalArgumentException("eventCount must be positive, got: " + eventCount);
        }

        RandomGenerator rng = new SplittableRandom(seed);
        ZoneMap zoneMap = world.zoneMap();
        List<String> zones = new ArrayList<>(zoneMap.centroids().keySet());
        List<LatentDonor> allDonors = new ArrayList<>(world.latentDonors().values());
        if (allDonors.isEmpty() || zones.isEmpty()) {
            return List.of();
        }

        // Pre-index compatible donors per requested blood group for O(1) sampling
        Map<BloodGroup, List<LatentDonor>> compatibleByGroup = new EnumMap<>(BloodGroup.class);
        for (BloodGroup reqGroup : BloodGroup.values()) {
            List<LatentDonor> compat = new ArrayList<>();
            for (LatentDonor d : allDonors) {
                if (CompatibilityTable.isCompatible(d.bloodGroup(), reqGroup)) {
                    compat.add(d);
                }
            }
            compatibleByGroup.put(reqGroup, compat.isEmpty() ? allDonors : compat);
        }

        Instant referenceTime = world.referenceTime();
        long horizonSeconds = params.historyMonths() * 30L * 24L * 3600L;

        // Sample event timestamps uniformly over the history horizon and sort chronologically
        long[] offsets = new long[eventCount];
        for (int i = 0; i < eventCount; i++) {
            offsets[i] = (long) (rng.nextDouble() * horizonSeconds);
        }
        Arrays.sort(offsets);

        Map<String, HistoryStats> runningHistory = new HashMap<>(allDonors.size());
        Map<String, List<Instant>> recentContacts = new HashMap<>(allDonors.size());
        List<TrainingLogEvent> events = new ArrayList<>(eventCount);

        // offsets are sorted ascending (0 = oldest offset? Wait: referenceTime - (horizonSeconds - offset) = oldest first)
        for (int i = 0; i < eventCount; i++) {
            Instant eventTime = referenceTime.minusSeconds(horizonSeconds - offsets[i]);

            // Sample request attributes identically to RequestGenerator arrival process:
            // uniform zone arrival rate, urgency mix P-06, blood group P-01
            String reqZone = zones.get(rng.nextInt(zones.size()));
            Urgency urgency = sampleUrgency(rng);
            BloodGroup reqGroup = sampleBloodGroup(rng);
            int units = sampleUnits(rng);
            Duration deadlineDuration = switch (urgency) {
                case CRITICAL -> Duration.ofHours(params.deadlineHoursCritical());
                case URGENT -> Duration.ofHours(params.deadlineHoursUrgent());
                case ROUTINE -> Duration.ofHours(params.deadlineHoursRoutine());
            };
            BloodRequest req = new BloodRequest(
                "TLOG-" + (i + 1),
                reqGroup,
                units,
                urgency,
                reqZone,
                eventTime,
                eventTime.plus(deadlineDuration)
            );

            List<LatentDonor> pool = compatibleByGroup.get(reqGroup);
            LatentDonor donor = pool.get(rng.nextInt(pool.size()));
            String donorId = donor.id();

            // Observable donor snapshot prior to this event's outcome
            HistoryStats statsBefore = runningHistory.getOrDefault(donorId, HistoryStats.empty());
            Optional<CurrentLocation> locAtTime = donor.snapshot().currentLocation()
                .filter(loc -> !loc.confirmedAt().isAfter(eventTime));
            DonorSnapshot snapshotAtTime = new DonorSnapshot(
                donorId,
                donor.snapshot().bloodGroup(),
                donor.snapshot().sex(),
                donor.snapshot().homeZone(),
                donor.snapshot().lastDonationDate(),
                donor.snapshot().state(),
                locAtTime,
                statsBefore
            );

            double distanceKm = zoneMap.distanceKm(donor.homeZone(), reqZone);
            Instant thirtyDaysAgo = eventTime.minus(Duration.ofDays(30));
            List<Instant> donorContacts = recentContacts.computeIfAbsent(donorId, k -> new ArrayList<>());
            int contactsLast30Days = 0;
            for (int cIdx = donorContacts.size() - 1; cIdx >= 0; cIdx--) {
                Instant ct = donorContacts.get(cIdx);
                if (ct.isBefore(thirtyDaysAgo)) {
                    break;
                }
                contactsLast30Days++;
            }

            double timeOfDayHour = eventTime.atZone(ZoneOffset.UTC).getHour()
                + eventTime.atZone(ZoneOffset.UTC).getMinute() / 60.0;

            Duration delay = responseModel.drawResponseDelay(donor, rng);
            long expiryMinutes = switch (urgency) {
                case CRITICAL -> params.expiryMinutesCritical();
                case URGENT -> params.expiryMinutesUrgent();
                case ROUTINE -> params.expiryMinutesRoutine();
            };

            boolean expired = delay.toMinutes() > expiryMinutes;
            boolean accepted;
            int accepts = statsBefore.accepts();
            int declines = statsBefore.declines();
            int noResponses = statsBefore.noResponses();

            if (expired) {
                accepted = false;
                noResponses++;
            } else {
                double p = responseModel.trueAcceptanceProbability(
                    donor,
                    req,
                    distanceKm,
                    contactsLast30Days,
                    timeOfDayHour
                );
                accepted = rng.nextDouble() < p;
                if (accepted) {
                    accepts++;
                } else {
                    declines++;
                }
            }

            donorContacts.add(eventTime);
            runningHistory.put(donorId, new HistoryStats(
                statsBefore.contacts() + 1,
                accepts,
                declines,
                noResponses,
                eventTime
            ));

            events.add(new TrainingLogEvent(snapshotAtTime, req, accepted, eventTime));
        }

        return Collections.unmodifiableList(events);
    }

    private Urgency sampleUrgency(RandomGenerator rng) {
        double r = rng.nextDouble();
        if (r < params.urgencyShareCritical()) {
            return Urgency.CRITICAL;
        } else if (r < params.urgencyShareCritical() + params.urgencyShareUrgent()) {
            return Urgency.URGENT;
        } else {
            return Urgency.ROUTINE;
        }
    }

    private int sampleUnits(RandomGenerator rng) {
        double r = rng.nextDouble();
        if (r < 0.35) return 1;
        if (r < 0.75) return 2;
        if (r < 0.90) return 3;
        return 4;
    }

    private BloodGroup sampleBloodGroup(RandomGenerator rng) {
        double r = rng.nextDouble();
        double cumulative = 0.0;
        for (Map.Entry<BloodGroup, Double> entry : populationFrequencies.entrySet()) {
            cumulative += entry.getValue();
            if (r <= cumulative) {
                return entry.getKey();
            }
        }
        return BloodGroup.O_POS;
    }

    @SuppressWarnings("unchecked")
    private static Map<BloodGroup, Double> loadDefaultPopulationFrequencies() {
        try (InputStream in = TrainingLogGenerator.class.getResourceAsStream("/sim/population.yaml")) {
            if (in == null) {
                throw new IllegalStateException("population.yaml not found at /sim/population.yaml");
            }
            Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
            Map<String, Object> root = yaml.load(in);
            Map<String, Object> freqs = (Map<String, Object>) root.get("frequencies");

            Map<BloodGroup, Double> map = new EnumMap<>(BloodGroup.class);
            for (Map.Entry<String, Object> entry : freqs.entrySet()) {
                BloodGroup bg = BloodGroup.fromCode(entry.getKey());
                double val = ((Number) entry.getValue()).doubleValue();
                map.put(bg, val);
            }
            return Collections.unmodifiableMap(map);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load /sim/population.yaml", e);
        }
    }
}
