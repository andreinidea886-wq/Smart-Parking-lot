import java.math.BigDecimal;

/** SUV or van vehicle subtype with its own space and fee rules. */
public final class SuvVan extends Vehicle {
    public SuvVan(String plate) { super(plate); }
    @Override public VehicleType getType() { return VehicleType.SUV_VAN; }
    @Override public SpaceType getRequiredSpaceType() { return SpaceType.SUV_VAN; }
    @Override public BigDecimal getHourlyRate() { return BigDecimal.valueOf(75); }
}
