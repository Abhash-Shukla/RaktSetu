package lifeline.eval.study.cal;

import lifeline.eval.runner.ExperimentConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalReportStudyTest {

    @Test
    @DisplayName("CalReportStudy computes calibration lift for S4 and S5B and writes CSV and manifest")
    void calStudyComputesLifts(@TempDir Path tempDir) {
        ExperimentConfig config = new ExperimentConfig(
            "CAL",
            List.of("S4", "S5B"),
            List.of("M1"),
            List.of(1001L, 1002L),
            tempDir.toString(),
            2
        );
        CalReportStudy study = new CalReportStudy(config, null, 10_000);
        CalReportStudy.Result res = study.run();

        assertThat(Files.exists(res.resultsCsvPath())).isTrue();
        assertThat(Files.exists(res.summaryCsvPath())).isTrue();
        assertThat(Files.exists(res.manifestPath())).isTrue();
        assertThat(res.summaryRows()).hasSize(2);
        for (CalReportStudy.SummaryRow row : res.summaryRows()) {
            assertThat(row.liftOverPool()).isGreaterThan(1.0);
        }
    }
}
