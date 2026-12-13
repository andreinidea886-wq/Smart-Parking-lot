import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Default owner and duplicate-reservation rules with a configured expiry window. */
public class DefaultReservationPolicy implements ReservationPolicy {
    @Override
    public void validateRequest(Driver driver, Vehicle vehicle, List<Reservation> existingReservations) {
        Driver checkedDriver = Validation.requireNonNull(driver, "driver");
        Vehicle checkedVehicle = Validation.requireNonNull(vehicle, "vehicle");
        List<Reservation> checkedReservations = Validation.requireNonNull(existingReservations, "existingReservations");

        boolean ownedVehicle = checkedDriver.getVehicles().stream()
            .anyMatch(item -> item.getPlate().equalsIgnoreCase(checkedVehicle.getPlate())
                && item.getType() == checkedVehicle.getType());
        if (!ownedVehicle) {
            throw new IllegalArgumentException("The vehicle is not registered to this driver");
        }

        boolean activeReservationExists = checkedReservations.stream()
            .anyMatch(reservation -> (reservation.getStatus() == ReservationStatus.RESERVED
                    || reservation.getStatus() == ReservationStatus.CHECKED_IN)
                && reservation.getDriverId().equals(checkedDriver.getId())
                && reservation.getPlate().equalsIgnoreCase(checkedVehicle.getPlate()));
        if (activeReservationExists) {
            throw new IllegalStateException("This vehicle already has an active reservation");
        }
    }

    @Override
    public Instant calculateExpiry(Instant arrivalAt, Duration reservationWindow) {
        Instant checkedArrival = Validation.requireNonNull(arrivalAt, "arrivalAt");
        Duration checkedWindow = Validation.requireNonNull(reservationWindow, "reservationWindow");
        if (checkedWindow.isNegative() || checkedWindow.isZero()) {
            throw new IllegalArgumentException("reservationWindow must be greater than zero");
        }
        try {
            Duration effectiveWindow = adjustWindow(checkedWindow);
            if (effectiveWindow.isNegative() || effectiveWindow.isZero()) {
                throw new IllegalArgumentException("effective reservation window must be greater than zero");
            }
            return checkedArrival.plus(effectiveWindow);
        } catch (ArithmeticException | java.time.DateTimeException exception) {
            throw new IllegalArgumentException("reservationWindow is too large", exception);
        }
    }

    protected Duration adjustWindow(Duration reservationWindow) {
        return reservationWindow;
    }
}
