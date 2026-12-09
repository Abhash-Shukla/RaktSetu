package lifeline.core.config;

/**
 * Deterministic tie-breaking strategy when two eligible candidates receive identical ranking scores.
 */
public enum TieBreakStrategy {
    /** Default: break score ties strictly by ascending donor ID. */
    DONOR_ID,
    /** Break score ties by least recently contacted donor (never contacted first), then ascending donor ID. */
    LEAST_RECENTLY_CONTACTED
}
