import java.time.Duration;

/** Expires unclaimed reservations after at most fifteen minutes. */
public final class ShortGraceReservationPolicy extends DefaultReservationPolicy {
    private static final Duration MAX_GRACE = Duration.ofMinutes(15);

    @Override
    protected Duration adjustWindow(Duration reservationWindow) {
        return reservationWindow.compareTo(MAX_GRACE) > 0 ? MAX_GRACE : reservationWindow;
    }
}
