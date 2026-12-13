import java.math.BigDecimal;

/** Truck or bus vehicle subtype with its own space and fee rules. */
public final class TruckBus extends Vehicle {
    public TruckBus(String plate) { super(plate); }
    @Override public VehicleType getType() { return VehicleType.TRUCK_BUS; }
    @Override public SpaceType getRequiredSpaceType() { return SpaceType.TRUCK_BUS; }
    @Override public BigDecimal getHourlyRate() { return BigDecimal.valueOf(100); }
}
