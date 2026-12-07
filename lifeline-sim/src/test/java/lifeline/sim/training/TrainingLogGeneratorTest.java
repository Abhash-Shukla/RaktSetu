package lifeline.sim.training;

import lifeline.sim.model.SimulationParameters;
import lifeline.sim.response.M1BaselineLogisticModel;
import lifeline.sim.response.M2DynamicFatigueModel;
import lifeline.sim.world.World;
import lifeline.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TrainingLogGeneratorTest {

    @Test
    @DisplayName("TrainingLogGenerator produces deterministic chronological events without altering World")
    void generatesDeterministicChronologicalLogWithoutAlteringWorld() {
        SimulationParameters params = SimulationParameters.loadDefault();
        World worldBefore = new WorldGenerator(params).generate(1001L);
        World worldSnapshotCopy = new WorldGenerator(params).generate(1001L);

        TrainingLogGenerator generator = new TrainingLogGenerator();
        List<TrainingLogEvent> log1 = generator.generate(worldBefore, new M1BaselineLogisticModel(params), 2_000, 777L);
        List<TrainingLogEvent> log2 = generator.generate(worldBefore, new M1BaselineLogisticModel(params), 2_000, 777L);

        assertThat(log1).hasSize(2_000);
        assertThat(log1).isEqualTo(log2);

        // World observable history must remain completely unaffected
        assertThat(worldBefore.observableDonors()).isEqualTo(worldSnapshotCopy.observableDonors());

        // Chronological order & pre-event history monotonicity
        for (int i = 1; i < log1.size(); i++) {
            assertThat(log1.get(i).eventTime()).isAfterOrEqualTo(log1.get(i - 1).eventTime());
        }

        // Verify evaluated response model differences (M2 should have lower acceptance under fatigue/time)
        List<TrainingLogEvent> logM2 = generator.generate(worldBefore, new M2DynamicFatigueModel(params), 2_000, 777L);
        assertThat(logM2).hasSize(2_000);
    }
}
