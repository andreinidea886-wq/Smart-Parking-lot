import java.math.BigDecimal;

/** Car vehicle subtype with car-space and fee rules. */
public final class Car extends Vehicle {
    public Car(String plate) { super(plate); }
    @Override public VehicleType getType() { return VehicleType.CAR; }
    @Override public SpaceType getRequiredSpaceType() { return SpaceType.CAR; }
    @Override public BigDecimal getHourlyRate() { return BigDecimal.valueOf(50); }
}
