import java.time.Duration;

/** Gives drivers twice the configured time to claim a reservation. */
public final class ExtendedGraceReservationPolicy extends DefaultReservationPolicy {
    @Override
    protected Duration adjustWindow(Duration reservationWindow) {
        return reservationWindow.multipliedBy(2);
    }
}
