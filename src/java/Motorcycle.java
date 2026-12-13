import java.math.BigDecimal;

/** Motorcycle vehicle subtype with motorcycle-space and fee rules. */
public final class Motorcycle extends Vehicle {
    public Motorcycle(String plate) { super(plate); }
    @Override public VehicleType getType() { return VehicleType.MOTORCYCLE; }
    @Override public SpaceType getRequiredSpaceType() { return SpaceType.MOTORCYCLE; }
    @Override public BigDecimal getHourlyRate() { return BigDecimal.valueOf(25); }
}
