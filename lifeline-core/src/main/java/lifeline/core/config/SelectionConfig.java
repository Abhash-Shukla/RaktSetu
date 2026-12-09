package lifeline.core.config;

import java.util.Objects;

/**
 * Top-N candidate selection configuration.
 *
 * @param defaultTopN      number of top candidates to present to staff (default 5)
 * @param tieBreakStrategy deterministic tie-breaking strategy (default {@link TieBreakStrategy#DONOR_ID})
 */
public record SelectionConfig(
    int defaultTopN,
    TieBreakStrategy tieBreakStrategy
) {
    public static final int DEFAULT_TOP_N = 5;
    public static final TieBreakStrategy DEFAULT_TIE_BREAK_STRATEGY = TieBreakStrategy.DONOR_ID;

    public SelectionConfig {
        if (defaultTopN <= 0) {
            throw new IllegalArgumentException("defaultTopN must be positive, got: " + defaultTopN);
        }
        Objects.requireNonNull(tieBreakStrategy, "tieBreakStrategy cannot be null");
    }

    public SelectionConfig(int defaultTopN) {
        this(defaultTopN, DEFAULT_TIE_BREAK_STRATEGY);
    }

    public static SelectionConfig defaults() {
        return new SelectionConfig(DEFAULT_TOP_N, DEFAULT_TIE_BREAK_STRATEGY);
    }
}
