import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.function.Function;

/** Common data and polymorphic behavior for parking vehicles. */
public abstract class Vehicle {
    private static final Map<VehicleType, Function<String, Vehicle>> SUBTYPES = Map.of(
        VehicleType.CAR, Car::new,
        VehicleType.MOTORCYCLE, Motorcycle::new,
        VehicleType.SUV_VAN, SuvVan::new,
        VehicleType.TRUCK_BUS, TruckBus::new
    );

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
        Function<String, Vehicle> constructor = SUBTYPES.get(checked);
        if (constructor == null) throw new IllegalArgumentException("Unsupported vehicle type: " + checked);
        return constructor.apply(plate);
    }
}
