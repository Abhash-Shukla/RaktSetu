package lifeline.eval.baseline;

import lifeline.core.config.TieBreakStrategy;
import lifeline.core.config.UrgencyProfile;
import lifeline.core.domain.PopulationFrequencyTable;
import lifeline.core.domain.ZoneMap;
import lifeline.core.factor.Context;
import lifeline.core.factor.RarityMode;
import lifeline.sim.engine.Matcher;
import lifeline.sim.model.SimulationParameters;
import lifeline.sim.oracle.Oracle;
import lifeline.sim.response.M1BaselineLogisticModel;
import lifeline.sim.response.ResponseModel;
import lifeline.sim.training.TrainingLogEvent;
import lifeline.sim.training.TrainingLogGenerator;
import lifeline.sim.world.World;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.random.RandomGenerator;

/**
 * Factory for creating systems S0 to S8, study variants, and custom weight profiles.
 */
public final class BaselineMatcherFactory {

    private static final Map<String, UrgencyProfile> CUSTOM_PROFILES = new ConcurrentHashMap<>();

    private BaselineMatcherFactory() {
    }

    public static void registerCustomProfile(String systemId, UrgencyProfile profile) {
        Objects.requireNonNull(systemId, "systemId cannot be null");
        Objects.requireNonNull(profile, "profile cannot be null");
        CUSTOM_PROFILES.put(systemId.toUpperCase(), profile);
    }

    public static Matcher create(
        String systemId,
        World world,
        Oracle oracle,
        RandomGenerator rng,
        long seed
    ) {
        return create(systemId, world, oracle, null, rng, seed);
    }

    public static Matcher create(
        String systemId,
        World world,
        Oracle oracle,
        ResponseModel responseModel,
        RandomGenerator rng,
        long seed
    ) {
        Objects.requireNonNull(systemId, "systemId cannot be null");
        Objects.requireNonNull(world, "world cannot be null");
        ZoneMap zoneMap = world.zoneMap();

        return switch (systemId.toUpperCase()) {
            case "S0", "S0_FCFS" -> new S0FcfsMatcher();
            case "S1", "S1_RANDOM" -> new S1RandomMatcher(rng);
            case "S2", "S2_NEAREST" -> new S2NearestDonorMatcher(zoneMap);
            case "S3", "S3_RULE_BASED" -> new S3RuleBasedMatcher(zoneMap);
            case "S4", "S4_HISTORY_ONLY" -> new S4ResponseHistoryMatcher();
            case "S5", "S5A", "S5_LEARNED_RANKER" -> S5LearnedRankerMatcher.train(world, zoneMap, seed);
            case "S5B", "S5B_LEARNED_RANKER" -> {
                ResponseModel rm = responseModel != null
                    ? responseModel
                    : new M1BaselineLogisticModel(world.parameters());
                TrainingLogGenerator logGen = new TrainingLogGenerator(
                    world.parameters(),
                    lifeline.eval.runner.ExperimentRunner.loadPopulationFrequencies()
                );
                List<TrainingLogEvent> logEvents = logGen.generate(world, rm, seed + 5000L);
                yield S5BLearnedRankerMatcher.train(logEvents, zoneMap, seed);
            }
            case "S6", "S6_LIFELINE_LOCKED", "S6_DEFAULT", "S6_TIER0_ON", "S6_TIER0_OFF", "S6_FALLBACK_ON", "S6_FALLBACK_OFF", "S6_DONOR_ID" -> new S6LifeLineLockedMatcher(zoneMap);
            case "S6_LEAST_RECENTLY_CONTACTED" -> new S6LifeLineLockedMatcher(
                zoneMap, UrgencyProfile.lockedSpec(), Duration.ofHours(24),
                PopulationFrequencyTable.defaultIndianPopulation(),
                Context.DEFAULT_HALF_DISTANCE_KM, TieBreakStrategy.LEAST_RECENTLY_CONTACTED, RarityMode.LINEAR_COMPLEMENT
            );
            case "S6_EXACT_MATCH_ONLY" -> new S6LifeLineLockedMatcher(
                zoneMap, UrgencyProfile.lockedSpec(), Duration.ofHours(24),
                PopulationFrequencyTable.defaultIndianPopulation(),
                Context.DEFAULT_HALF_DISTANCE_KM, TieBreakStrategy.DONOR_ID, RarityMode.EXACT_MATCH_ONLY
            );
            case "S6_LOG_GRADIENT" -> new S6LifeLineLockedMatcher(
                zoneMap, UrgencyProfile.lockedSpec(), Duration.ofHours(24),
                PopulationFrequencyTable.defaultIndianPopulation(),
                Context.DEFAULT_HALF_DISTANCE_KM, TieBreakStrategy.DONOR_ID, RarityMode.LOG_GRADIENT
            );
            case "S7", "S7_LIFELINE_EXTENSION" -> new S7LifeLineExtensionMatcher(zoneMap);
            case "S8", "S8_ORACLE" -> {
                Objects.requireNonNull(oracle, "oracle is required for S8");
                yield new S8OracleMatcher(oracle, zoneMap);
            }
            case "S6_NO_PROXIMITY" -> E2AblationMatcher.createNoProximity(zoneMap);
            case "S6_NO_RARITY" -> E2AblationMatcher.createNoRarity(zoneMap);
            case "S6_NO_FRESHNESS" -> E2AblationMatcher.createNoFreshness(zoneMap);
            case "S6_SINGLE_URGENCY" -> E2AblationMatcher.createSingleUrgency(zoneMap);
            case "S7_NO_RESPONSIVENESS" -> E2AblationMatcher.createS7NoResponsiveness(zoneMap);
            default -> {
                UrgencyProfile custom = CUSTOM_PROFILES.get(systemId.toUpperCase());
                if (custom != null) {
                    yield new S6LifeLineLockedMatcher(zoneMap, custom, Duration.ofHours(24), PopulationFrequencyTable.defaultIndianPopulation());
                }
                throw new IllegalArgumentException("Unknown system ID: " + systemId);
            }
        };
    }
}
