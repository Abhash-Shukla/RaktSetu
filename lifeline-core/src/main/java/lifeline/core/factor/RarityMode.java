package lifeline.core.factor;

/**
 * Parameterization of the soft rarity conservation penalty for non-exact compatible donors.
 */
public enum RarityMode {
    /** Default: linear complement {@code -(1.0 - f)} where f is population frequency. */
    LINEAR_COMPLEMENT,
    /** Constant penalty {@code -1.0} for any non-exact compatible donor. */
    EXACT_MATCH_ONLY,
    /** Log-frequency gradient proportional to {@code log(1/f)}, scaled to [0, 1]. */
    LOG_GRADIENT
}
