import java.math.BigDecimal;
import java.time.Duration;

/** Common data and polymorphic behavior for parking vehicles. */
public abstract class Vehicle {
    private final String plate;

    protected Vehicle(String plate) {
        this.plate = Validation.requireText(plate, "plate");
    }

    public final String getPlate() { return plate; }
    public abstract VehicleType getType();
    public abstract SpaceType getRequiredSpaceType();
    public abstract BigDecimal getHourlyRate();

    public boolean isCompatible(ParkingSpace space) {
        return space != null && space.getType() == getRequiredSpaceType();
    }

    public BigDecimal calculateFee(Duration duration) {
        Duration checked = Validation.requireNonNull(duration, "duration");
        if (checked.isNegative()) throw new IllegalArgumentException("duration cannot be negative");
        long seconds = checked.getSeconds();
        long hours = Math.max(1, seconds / 3600 + (seconds % 3600 == 0 && checked.getNano() == 0 ? 0 : 1));
        return getHourlyRate().multiply(BigDecimal.valueOf(hours));
    }

    /** Creates the concrete vehicle subtype selected by the driver. */
    public static Vehicle create(String plate, VehicleType type) {
        VehicleType checked = Validation.requireNonNull(type, "type");
        switch (checked) {
            case CAR: return new Car(plate);
            case MOTORCYCLE: return new Motorcycle(plate);
            case SUV_VAN: return new SuvVan(plate);
            case TRUCK_BUS: return new TruckBus(plate);
            default: throw new IllegalArgumentException("Unsupported vehicle type: " + checked);
        }
    }
}
