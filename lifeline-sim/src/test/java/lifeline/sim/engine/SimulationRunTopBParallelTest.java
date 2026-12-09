package lifeline.sim.engine;

import lifeline.core.domain.BloodGroup;
import lifeline.core.domain.BloodRequest;
import lifeline.core.domain.DonorSnapshot;
import lifeline.core.domain.Urgency;
import lifeline.sim.model.SimulationParameters;
import lifeline.sim.response.M1BaselineLogisticModel;
import lifeline.sim.world.World;
import lifeline.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SimulationRunTopBParallelTest {

    @Test
    @DisplayName("runTopBParallel notifies up to B donors at once with no sequential fallback")
    void notifiesTopBAtOnceWithoutSequentialFallback() {
        SimulationParameters params = SimulationParameters.loadDefault();
        World world = new WorldGenerator(params).generate(1001L);
        String zone = world.zoneMap().centroids().keySet().iterator().next();
        Instant now = world.referenceTime();

        BloodRequest req = new BloodRequest(
            "REQ-PAR-1",
            BloodGroup.O_POS,
            1,
            Urgency.CRITICAL,
            zone,
            now,
            now.plus(Duration.ofHours(2))
        );

        Matcher deterministicMatcher = new Matcher() {
            @Override
            public String name() {
                return "TEST_DET";
            }

            @Override
            public Optional<String> selectNextCandidate(BloodRequest r, List<DonorSnapshot> pool, Set<String> contacted) {
                return pool.stream()
                    .filter(d -> !contacted.contains(d.id()))
                    .min(Comparator.comparing(DonorSnapshot::id))
                    .map(DonorSnapshot::id);
            }
        };

        SimulationRun simRun = new SimulationRun();
        SimulationResult res = simRun.runTopBParallel(
            world,
            deterministicMatcher,
            new M1BaselineLogisticModel(params),
            List.of(req),
            1001L,
            5
        );

        long notifiedCount = res.eventLog().stream()
            .filter(e -> e.type() == SimulationEventType.DONOR_NOTIFIED)
            .count();

        assertThat(notifiedCount).isEqualTo(5);
        assertThat(res.totalNotificationsSent()).isEqualTo(5);
    }
}
