package lifeline.sim.training;

import lifeline.core.domain.BloodRequest;
import lifeline.core.domain.DonorSnapshot;

import java.time.Instant;
import java.util.Objects;

/**
 * Single observable outreach event in a simulated historical training log.
 * <p>
 * Exposes exclusively observable fields ({@link DonorSnapshot}, {@link BloodRequest},
 * outcome, and timestamp). Never exposes {@code LatentDonor} or true probabilities.
 *
 * @param donorSnapshot observable donor snapshot at the moment of outreach (prior to this event's outcome)
 * @param request       simulated request sampled like the arrival process
 * @param accepted      observed outreach outcome (true if accepted within expiry window)
 * @param eventTime     chronological timestamp of the outreach event
 */
public record TrainingLogEvent(
    DonorSnapshot donorSnapshot,
    BloodRequest request,
    boolean accepted,
    Instant eventTime
) {
    public TrainingLogEvent {
        Objects.requireNonNull(donorSnapshot, "donorSnapshot cannot be null");
        Objects.requireNonNull(request, "request cannot be null");
        Objects.requireNonNull(eventTime, "eventTime cannot be null");
    }
}
