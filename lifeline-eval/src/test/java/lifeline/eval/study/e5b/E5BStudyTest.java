package lifeline.eval.study.e5b;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class E5BStudyTest {

    @Test
    @DisplayName("E5BStudy runs S6 sequential vs S6_TOPB_PARALLEL for B in {5, 10} and writes CSV and manifest")
    void runsSequentialVsTopBParallel(@TempDir Path tempDir) throws Exception {
        E5BStudy.Config cfg = new E5BStudy.Config(
            List.of(5, 10),
            List.of("M1"),
            List.of(1001L),
            tempDir.toString(),
            2,
            null
        );
        E5BStudy.Result res = new E5BStudy(cfg).run();

        assertThat(Files.exists(res.csvPath())).isTrue();
        assertThat(Files.exists(res.manifestPath())).isTrue();
        String csv = Files.readString(res.csvPath());
        assertThat(csv).contains("E5B_B5,S6,M1,1001,");
        assertThat(csv).contains("E5B_B5,S6_TOPB_PARALLEL,M1,1001,");
        assertThat(csv).contains("E5B_B10,S6,M1,1001,");
        assertThat(csv).contains("E5B_B10,S6_TOPB_PARALLEL,M1,1001,");
    }
}
