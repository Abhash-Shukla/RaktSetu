package lifeline.eval.study.e11;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class E11StudyTest {

    @Test
    @DisplayName("E11Study sweeps proximity half-distance {5, 10} and includes S2 and S4 baselines")
    void sweepsHalfDistancesAndIncludesBaselines(@TempDir Path tempDir) throws Exception {
        E11Study.Config cfg = new E11Study.Config(
            List.of(5.0, 10.0),
            List.of("M1"),
            List.of(1001L),
            tempDir.toString(),
            2,
            null,
            null
        );
        E11Study.Result res = new E11Study(cfg).run();

        assertThat(Files.exists(res.csvPath())).isTrue();
        assertThat(Files.exists(res.manifestPath())).isTrue();
        String csv = Files.readString(res.csvPath());
        assertThat(csv).contains("E11_5KM,S6,M1,1001,");
        assertThat(csv).contains("E11_10KM,S7,M1,1001,");
        assertThat(csv).contains("E11_5KM,S2,M1,1001,");
        assertThat(csv).contains("E11_10KM,S4,M1,1001,");
    }
}
