package lifeline.eval.study.e3b;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class E3BStudyTest {

    @Test
    @DisplayName("E3BStudy evaluates all four rarity variants across scarcity multipliers")
    void evaluatesRarityVariants(@TempDir Path tempDir) throws Exception {
        E3BStudy.Config cfg = new E3BStudy.Config(
            List.of(1.0),
            List.of("S6_EXACT_MATCH_ONLY", "S6", "S6_LOG_GRADIENT", "S6_NO_RARITY"),
            List.of("M1"),
            List.of(1001L),
            tempDir.toString(),
            2,
            null
        );
        E3BStudy.Result res = new E3BStudy(cfg).run();

        assertThat(Files.exists(res.csvPath())).isTrue();
        assertThat(Files.exists(res.manifestPath())).isTrue();
        String csv = Files.readString(res.csvPath());
        assertThat(csv).contains("E3B_1.0X,S6_EXACT_MATCH_ONLY,M1,1001,");
        assertThat(csv).contains("E3B_1.0X,S6,M1,1001,");
        assertThat(csv).contains("E3B_1.0X,S6_LOG_GRADIENT,M1,1001,");
        assertThat(csv).contains("E3B_1.0X,S6_NO_RARITY,M1,1001,");
    }
}
