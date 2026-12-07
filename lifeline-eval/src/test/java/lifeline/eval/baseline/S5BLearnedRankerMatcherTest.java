package lifeline.eval.baseline;

import lifeline.core.domain.BloodGroup;
import lifeline.core.domain.BloodRequest;
import lifeline.core.domain.DonorSnapshot;
import lifeline.core.domain.Urgency;
import lifeline.sim.model.SimulationParameters;
import lifeline.sim.response.M1BaselineLogisticModel;
import lifeline.sim.training.TrainingLogEvent;
import lifeline.sim.training.TrainingLogGenerator;
import lifeline.sim.world.World;
import lifeline.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class S5BLearnedRankerMatcherTest {

    @Test
    @DisplayName("S5B trains deterministically for a fixed seed, respects 80/20 time split, and achieves validation AUC > 0.5")
    void deterministicTimeSplitAndValidationAucAboveChance() {
        SimulationParameters params = SimulationParameters.loadDefault();
        World world = new WorldGenerator(params).generate(1001L);
        TrainingLogGenerator logGen = new TrainingLogGenerator();

        List<TrainingLogEvent> events1 = logGen.generate(world, new M1BaselineLogisticModel(params), 20_000, 999L);
        List<TrainingLogEvent> events2 = logGen.generate(world, new M1BaselineLogisticModel(params), 20_000, 999L);

        S5BLearnedRankerMatcher m1 = S5BLearnedRankerMatcher.train(events1, world.zoneMap(), 1001L);
        S5BLearnedRankerMatcher m2 = S5BLearnedRankerMatcher.train(events2, world.zoneMap(), 1001L);

        assertThat(m1.weights()).containsExactly(m2.weights());
        assertThat(m1.validationAuc()).isEqualTo(m2.validationAuc());
        assertThat(m1.validationLogLoss()).isEqualTo(m2.validationLogLoss());

        // 80/20 time split respected
        assertThat(m1.trainSize()).isEqualTo(16_000);
        assertThat(m1.validationSize()).isEqualTo(4_000);
        assertThat(m1.trainMaxTime()).isBeforeOrEqualTo(m1.validationMinTime());

        // Validation AUC strictly above random (0.5)
        assertThat(m1.validationAuc()).isGreaterThan(0.5);
        assertThat(m1.validationLogLoss()).isGreaterThan(0.0).isLessThan(1.0);

        // Ranking uses only observable fields and works deterministically
        String zone = world.zoneMap().centroids().keySet().iterator().next();
        BloodRequest req = new BloodRequest(
            "REQ-TEST",
            BloodGroup.O_POS,
            1,
            Urgency.CRITICAL,
            zone,
            world.referenceTime(),
            world.referenceTime().plus(Duration.ofHours(2))
        );
        List<DonorSnapshot> pool = world.observableDonors().subList(0, 100);
        assertThat(m1.selectNextCandidate(req, pool, Set.of()))
            .isEqualTo(m2.selectNextCandidate(req, pool, Set.of()));
    }
}
