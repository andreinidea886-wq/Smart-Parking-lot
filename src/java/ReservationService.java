import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Coordinates reservation creation, cancellation, and expiry.
 */
public class ReservationService {
    private final List<Reservation> reservations;
    private final ParkingLot parkingLot;
    private final Duration reservationWindow;
    private final ReservationPolicy reservationPolicy;

    public ReservationService(ParkingLot parkingLot, Duration reservationWindow, ReservationPolicy reservationPolicy) {
        this.parkingLot = Validation.requireNonNull(parkingLot, "parkingLot");
        this.reservationWindow = Validation.requireNonNull(reservationWindow, "reservationWindow");
        this.reservationPolicy = Validation.requireNonNull(reservationPolicy, "reservationPolicy");
        if (reservationWindow.isNegative() || reservationWindow.isZero()) {
            throw new IllegalArgumentException("reservationWindow must be greater than zero");
        }
        this.reservations = new ArrayList<>();
    }

    public List<Reservation> getReservations() {
        return Collections.unmodifiableList(reservations);
    }

    public ParkingLot getParkingLot() {
        return parkingLot;
    }

    public Duration getReservationWindow() {
        return reservationWindow;
    }

    public Reservation reserve(Driver driver, Vehicle vehicle) {
        Driver checkedDriver = Validation.requireNonNull(driver, "driver");
        Vehicle checkedVehicle = Validation.requireNonNull(vehicle, "vehicle");
        reservationPolicy.validateRequest(checkedDriver, checkedVehicle,
            Collections.unmodifiableList(reservations));

        Instant arrivalAt = Instant.now();
        Instant expiresAt = reservationPolicy.calculateExpiry(arrivalAt, reservationWindow);

        ParkingSpace space = parkingLot.assignSpace(checkedVehicle);
        if (space == null) {
            throw new IllegalStateException("No compatible space is available");
        }

        Reservation reservation = new Reservation(
            UUID.randomUUID().toString(),
            checkedDriver.getId(),
            checkedVehicle.getPlate(),
            checkedVehicle.getType(),
            space,
            arrivalAt,
            expiresAt
        );
        reservations.add(reservation);
        return reservation;
    }

    public void cancel(Reservation reservation) {
        Reservation checkedReservation = Validation.requireNonNull(reservation, "reservation");
        if (!reservations.contains(checkedReservation)) {
            throw new IllegalArgumentException("Reservation is not managed by this service");
        }
        checkedReservation.cancel();
    }

    public void expireOverdue() {
        Instant now = Instant.now();
        for (Reservation reservation : reservations) {
            reservation.expireIfOverdue(now);
        }
    }
}
