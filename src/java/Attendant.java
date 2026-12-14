import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.time.Instant;


/**
 * Represents an attendant who records parking entries and exits.
 */
public class Attendant extends User {
    private final List<ParkingSession> assignedSessions;
    private final ParkingService parkingService;

    public Attendant(String id, String name, String contact, ParkingService parkingService) {
        super(id, name, contact);
        this.parkingService = Validation.requireNonNull(parkingService, "parkingService");
        this.assignedSessions = new ArrayList<>();
    }

    public List<ParkingSession> getAssignedSessions() {
        return Collections.unmodifiableList(assignedSessions);
    }

    public ParkingService getParkingService() {
        return parkingService;
    }

    public ParkingSession recordEntry(Vehicle vehicle) {
        Vehicle checkedVehicle = Validation.requireNonNull(vehicle, "vehicle");
        requireNoActiveSession(checkedVehicle);
        ParkingSession session = parkingService.startSession(checkedVehicle);
        assignedSessions.add(session);
        return session;
    }

    /** Checks in a reserved space and records the corresponding parking session. */
    public ParkingSession recordReservedEntry(Reservation reservation) {
        Reservation checkedReservation = Validation.requireNonNull(reservation, "reservation");
        if (parkingService.getParkingLot().getSpaces().stream()
                .noneMatch(space -> space == checkedReservation.getSpace())) {
            throw new IllegalArgumentException("The reservation belongs to a different parking lot");
        }
        Vehicle vehicle = Vehicle.create(checkedReservation.getPlate(), checkedReservation.getVehicleType());
        requireNoActiveSession(vehicle);
        checkedReservation.checkIn();
        ParkingSession session = new ParkingSession(vehicle, checkedReservation.getSpace(),
            Instant.now(), checkedReservation.getReference());
        assignedSessions.add(session);
        return session;
    }

    /** Records entry after the parking service grants this request its FIFO offer. */
    public ParkingSession recordWaitingEntry(String requestId) {
        WaitingRequest request = parkingService.getWaitingQueue().getRequests().stream()
            .filter(item -> item.getId().equals(requestId)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Waiting request was not found"));
        requireNoActiveSession(request.getVehicle());
        ParkingSession session = parkingService.claimWaitingOffer(requestId);
        assignedSessions.add(session);
        return session;
    }

    public void recordExit(ParkingSession session) {
        Validation.requireNonNull(session, "session");
        if (!assignedSessions.contains(session)) {
            throw new IllegalArgumentException("This session is not assigned to the attendant");
        }
        parkingService.endSession(session);
        assignedSessions.remove(session);
    }

    public void assistDriver(Driver driver) {
        Validation.requireNonNull(driver, "driver");
    }

    private void requireNoActiveSession(Vehicle vehicle) {
        boolean alreadyParked = assignedSessions.stream()
            .anyMatch(session -> session.getStatus() == SessionStatus.ACTIVE
                && session.getVehicle().getPlate().equalsIgnoreCase(vehicle.getPlate()));
        if (alreadyParked) {
            throw new IllegalStateException("This vehicle already has an active session with the attendant");
        }
    }
}
