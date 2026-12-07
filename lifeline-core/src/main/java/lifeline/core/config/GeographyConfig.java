package lifeline.core.config;

/**
 * Geographical routing configuration.
 *
 * @param roadFactor              road distance multiplier over great-circle haversine (default 1.3 per P-04)
 * @param locationFreshnessHours  maximum age in hours for a reported current location to be trusted (default 24h per P-13)
 * @param proximityHalfDistanceKm proximity half-distance decay constant in km (default 10.0 km per P-18)
 */
public record GeographyConfig(
    double roadFactor,
    int locationFreshnessHours,
    double proximityHalfDistanceKm
) {
    public static final double DEFAULT_ROAD_FACTOR = 1.3;
    public static final int DEFAULT_FRESHNESS_HOURS = 24;
    public static final double DEFAULT_PROXIMITY_HALF_DISTANCE_KM = 10.0;

    public GeographyConfig {
        if (roadFactor < 1.0) {
            throw new IllegalArgumentException("roadFactor must be at least 1.0, got: " + roadFactor);
        }
        if (locationFreshnessHours < 0) {
            throw new IllegalArgumentException("locationFreshnessHours cannot be negative, got: " + locationFreshnessHours);
        }
        if (proximityHalfDistanceKm <= 0.0) {
            throw new IllegalArgumentException("proximityHalfDistanceKm must be positive, got: " + proximityHalfDistanceKm);
        }
    }

    public GeographyConfig(double roadFactor, int locationFreshnessHours) {
        this(roadFactor, locationFreshnessHours, DEFAULT_PROXIMITY_HALF_DISTANCE_KM);
    }

    public static GeographyConfig defaults() {
        return new GeographyConfig(DEFAULT_ROAD_FACTOR, DEFAULT_FRESHNESS_HOURS, DEFAULT_PROXIMITY_HALF_DISTANCE_KM);
    }
}
