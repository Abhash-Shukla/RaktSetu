package lifeline.eval.study.e12;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class E12StudyTest {

    @Test
    @DisplayName("E12Study compares DONOR_ID vs LEAST_RECENTLY_CONTACTED and reports donors_ever_contacted_share")
    void comparesTieBreakStrategies(@TempDir Path tempDir) throws Exception {
        E12Study.Config cfg = new E12Study.Config(
            List.of("S6_DONOR_ID", "S6_LEAST_RECENTLY_CONTACTED"),
            List.of("M1"),
            List.of(1001L),
            tempDir.toString(),
            2,
            null
        );
        E12Study.Result res = new E12Study(cfg).run();

        assertThat(Files.exists(res.csvPath())).isTrue();
        assertThat(Files.exists(res.manifestPath())).isTrue();
        String csv = Files.readString(res.csvPath());
        assertThat(csv).contains("E12,S6_DONOR_ID,M1,1001,donors_ever_contacted_share,");
        assertThat(csv).contains("E12,S6_LEAST_RECENTLY_CONTACTED,M1,1001,donors_ever_contacted_share,");
    }
}
