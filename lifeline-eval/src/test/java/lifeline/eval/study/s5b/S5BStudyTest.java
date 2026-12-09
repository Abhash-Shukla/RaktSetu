package lifeline.eval.study.s5b;

import lifeline.eval.runner.ExperimentConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class S5BStudyTest {

    @Test
    @DisplayName("S5BStudy registers S5A and S5B, writes validation AUC/log loss, and respects E1 CSV schema")
    void s5bStudyProducesResultsAndValidationMetrics(@TempDir Path tempDir) throws Exception {
        ExperimentConfig config = new ExperimentConfig(
            "S5B",
            List.of("S5A", "S5B", "S6"),
            List.of("M1"),
            List.of(1001L),
            tempDir.toString(),
            2
        );
        S5BStudy study = new S5BStudy(config, null, 10_000);
        S5BStudy.Result result = study.run();

        assertThat(Files.exists(result.csvPath())).isTrue();
        assertThat(Files.exists(result.validationCsvPath())).isTrue();
        assertThat(Files.exists(result.manifestPath())).isTrue();

        String csv = Files.readString(result.csvPath());
        assertThat(csv).contains(",S5A,M1,1001,");
        assertThat(csv).contains(",S5B,M1,1001,");
        assertThat(csv).contains(",S6,M1,1001,");
        assertThat(csv).contains("s5b_validation_auc");
        assertThat(csv).contains("s5b_validation_log_loss");

        assertThat(result.validationRecords()).hasSize(1);
        assertThat(result.validationRecords().get(0).validationAuc()).isGreaterThan(0.5);
    }
}
