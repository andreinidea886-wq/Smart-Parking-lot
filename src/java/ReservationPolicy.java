import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Variable reservation rules used by the reservation workflow. */
public interface ReservationPolicy {
    void validateRequest(Driver driver, Vehicle vehicle, List<Reservation> existingReservations);
    Instant calculateExpiry(Instant arrivalAt, Duration reservationWindow);
}
