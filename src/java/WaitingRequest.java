import java.time.Instant;
import java.util.UUID;

/** A vehicle waiting for the next compatible parking space. */
public final class WaitingRequest {
    private final String id;
    private final String driverName;
    private final Vehicle vehicle;
    private final Instant queuedAt;
    private String offeredSpaceId;
    private Instant offeredAt;

    public WaitingRequest(String driverName, Vehicle vehicle) {
        this.id = UUID.randomUUID().toString();
        this.driverName = Validation.requireText(driverName, "driverName");
        this.vehicle = Validation.requireNonNull(vehicle, "vehicle");
        this.queuedAt = Instant.now();
    }

    public String getId() { return id; }
    public String getDriverName() { return driverName; }
    public Vehicle getVehicle() { return vehicle; }
    public Instant getQueuedAt() { return queuedAt; }
    public String getOfferedSpaceId() { return offeredSpaceId; }
    public Instant getOfferedAt() { return offeredAt; }
    public boolean hasOffer() { return offeredSpaceId != null; }
    public boolean isOfferExpired(Instant now) {
        return hasOffer() && offeredAt != null && !offeredAt.plusSeconds(300).isAfter(now);
    }
    void offerSpace(ParkingSpace space) {
        this.offeredSpaceId = Validation.requireNonNull(space, "space").getId();
        this.offeredAt = Instant.now();
    }
}
