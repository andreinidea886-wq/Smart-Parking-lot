import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;


/**
 * Coordinates space assignment and parking-session start and end.
 */
public class ParkingService {
    private final int maxSessionHours;
    private final ParkingLot parkingLot;
    private final ParkingQueue waitingQueue = new ParkingQueue();

    public ParkingService(ParkingLot parkingLot, int maxSessionHours) {
        this.parkingLot = Validation.requireNonNull(parkingLot, "parkingLot");
        this.maxSessionHours = Validation.requirePositive(maxSessionHours, "maxSessionHours");
    }

    public int getMaxSessionHours() {
        return maxSessionHours;
    }

    public ParkingLot getParkingLot() {
        return parkingLot;
    }

    public ParkingQueue getWaitingQueue() { return waitingQueue; }

    public WaitingRequest joinWaitingQueue(String driverName, Vehicle vehicle) {
        WaitingRequest request = waitingQueue.join(driverName, vehicle);
        waitingQueue.offerAvailableSpaces(parkingLot);
        return request;
    }

    public boolean cancelWaitingRequest(String requestId) {
        WaitingRequest request = waitingQueue.getRequests().stream()
            .filter(item -> item.getId().equals(requestId)).findFirst().orElse(null);
        if (request == null) return false;
        if (request.hasOffer()) {
            parkingLot.getSpaces().stream().filter(space -> space.getId().equals(request.getOfferedSpaceId()))
                .findFirst().filter(space -> space.getStatus() == SpaceStatus.RESERVED)
                .ifPresent(ParkingSpace::release);
        }
        boolean cancelled = waitingQueue.cancel(requestId);
        waitingQueue.offerAvailableSpaces(parkingLot);
        return cancelled;
    }

    public ParkingSession claimWaitingOffer(String requestId) {
        WaitingRequest request = waitingQueue.getRequests().stream()
            .filter(item -> item.getId().equals(requestId)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Waiting request was not found"));
        waitingQueue.offerAvailableSpaces(parkingLot);
        if (request.isOfferExpired(Instant.now())) {
            throw new IllegalStateException("The waiting offer expired; join the queue again");
        }
        if (!request.hasOffer()) throw new IllegalStateException("No parking space has been offered yet");
        ParkingSpace space = parkingLot.getSpaces().stream()
            .filter(item -> item.getId().equals(request.getOfferedSpaceId())).findFirst()
            .orElseThrow(() -> new IllegalStateException("Offered parking space no longer exists"));
        if (space.getStatus() != SpaceStatus.RESERVED) {
            throw new IllegalStateException("Offered parking space is no longer reserved");
        }
        space.occupy();
        waitingQueue.cancel(requestId);
        return new ParkingSession(request.getVehicle(), space, Instant.now(), null);
    }

    public List<ParkingSpace> findAvailable(VehicleType type) {
        return parkingLot.availableSpaces(Validation.requireNonNull(type, "type"));
    }

    public List<ParkingSpace> findAvailable(Vehicle vehicle) {
        Vehicle checkedVehicle = Validation.requireNonNull(vehicle, "vehicle");
        return parkingLot.getSpaces().stream()
            .filter(space -> space.getStatus() == SpaceStatus.AVAILABLE)
            .filter(checkedVehicle::isCompatible)
            .collect(Collectors.toList());
    }

    public ParkingSession startSession(Vehicle vehicle) {
        Validation.requireNonNull(vehicle, "vehicle");
        List<ParkingSpace> spaces = findAvailable(vehicle);
        for (ParkingSpace space : spaces) {
            ParkingSession session = startSession(vehicle, space);
            if (session != null) {
                return session;
            }
        }
        throw new IllegalStateException("No compatible space is available");
    }

    public ParkingSession startSession(Vehicle vehicle, ParkingSpace space) {
        Validation.requireNonNull(vehicle, "vehicle");
        Validation.requireNonNull(space, "space");
        if (parkingLot.getSpaces().stream().noneMatch(candidate -> candidate == space)) {
            throw new IllegalArgumentException("The space does not belong to this parking lot");
        }
        if (!vehicle.isCompatible(space)) {
            throw new IllegalArgumentException("The space is not compatible with this vehicle");
        }
        if (space.getStatus() != SpaceStatus.AVAILABLE) {
            throw new IllegalStateException("A walk-in session requires an available space; reserved spaces must check in through a reservation");
        }
        space.occupy();
        return new ParkingSession(vehicle, space, Instant.now(), null);
    }

    public void endSession(ParkingSession session) {
        Validation.requireNonNull(session, "session");
        if (!session.close(Instant.now())) {
            throw new IllegalStateException("The parking session is already closed");
        }
        waitingQueue.offerAvailableSpaces(parkingLot);
    }
}
