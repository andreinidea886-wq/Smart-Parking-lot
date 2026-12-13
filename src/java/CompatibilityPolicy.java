/**
 * Defines which vehicle types can use each parking-space type.
 */
public final class CompatibilityPolicy {
    private CompatibilityPolicy() { }

    public static boolean isCompatible(VehicleType vehicle, SpaceType space) {
        Vehicle checkedVehicle = Vehicle.create("compatibility-check", vehicle);
        Validation.requireNonNull(space, "space");
        return checkedVehicle.getRequiredSpaceType() == space;
    }
}
