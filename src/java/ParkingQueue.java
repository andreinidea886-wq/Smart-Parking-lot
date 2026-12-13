import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** Maintains FIFO order and offers each newly available space to the earliest compatible vehicle. */
public final class ParkingQueue {
    private final List<WaitingRequest> requests = new ArrayList<>();

    public List<WaitingRequest> getRequests() {
        return Collections.unmodifiableList(requests);
    }

    public WaitingRequest join(String driverName, Vehicle vehicle) {
        String checkedName = Validation.requireText(driverName, "driverName");
        Vehicle checkedVehicle = Validation.requireNonNull(vehicle, "vehicle");
        boolean duplicate = requests.stream().anyMatch(request -> request.getDriverName().equalsIgnoreCase(checkedName)
            && request.getVehicle().getPlate().equalsIgnoreCase(checkedVehicle.getPlate()));
        if (duplicate) throw new IllegalStateException("This driver and vehicle are already in the waiting queue");
        WaitingRequest request = new WaitingRequest(checkedName, checkedVehicle);
        requests.add(request);
        return request;
    }

    public boolean cancel(String requestId) {
        String checkedId = Validation.requireText(requestId, "requestId");
        return requests.removeIf(request -> request.getId().equals(checkedId));
    }

    /** Reserves every free space for the earliest queued vehicle that can use it. */
    public List<WaitingRequest> offerAvailableSpaces(ParkingLot lot) {
        ParkingLot checkedLot = Validation.requireNonNull(lot, "lot");
        Instant now = Instant.now();
        List<WaitingRequest> expiredOffers = requests.stream()
            .filter(request -> request.isOfferExpired(now)).collect(Collectors.toList());
        for (WaitingRequest expired : expiredOffers) {
            checkedLot.getSpaces().stream().filter(space -> space.getId().equals(expired.getOfferedSpaceId()))
                .findFirst().filter(space -> space.getStatus() == SpaceStatus.RESERVED)
                .ifPresent(ParkingSpace::release);
            requests.remove(expired);
        }
        List<WaitingRequest> offered = new ArrayList<>();
        for (ParkingSpace space : checkedLot.getSpaces()) {
            if (space.getStatus() != SpaceStatus.AVAILABLE) continue;
            WaitingRequest next = requests.stream()
                .filter(request -> !request.hasOffer())
                .filter(request -> request.getVehicle().isCompatible(space))
                .findFirst().orElse(null);
            if (next != null && space.reserve()) {
                next.offerSpace(space);
                offered.add(next);
            }
        }
        return Collections.unmodifiableList(offered);
    }
}
