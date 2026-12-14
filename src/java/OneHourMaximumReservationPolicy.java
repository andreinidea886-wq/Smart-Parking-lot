import java.time.Duration;
import java.time.Instant;

/** Caps the configured reservation claim window at one hour. */
public final class OneHourMaximumReservationPolicy extends DefaultReservationPolicy {
    private static final Duration MAXIMUM_WINDOW = Duration.ofHours(1);

    @Override
    protected Duration adjustWindow(Duration reservationWindow) {
        return reservationWindow.compareTo(MAXIMUM_WINDOW) > 0
            ? MAXIMUM_WINDOW
            : reservationWindow;
    }

    /** Small standalone demo for the Week 4 design checkpoint. */
    public static void main(String[] args) {
        OneHourMaximumReservationPolicy policy = new OneHourMaximumReservationPolicy();
        Instant arrival = Instant.parse("2026-12-14T09:00:00Z");
        Instant expiry = policy.calculateExpiry(arrival, Duration.ofHours(2));

        System.out.println("Configured reservation window: 2 hours");
        System.out.println("New one-hour maximum policy expires at: " + expiry);
    }
}
