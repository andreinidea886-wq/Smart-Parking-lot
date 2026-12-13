/**
 * Defines which vehicle types can use each parking-space type.
 */
public final class CompatibilityPolicy {
    private CompatibilityPolicy() { }

    public static boolean isCompatible(VehicleType vehicle, SpaceType space) {
        Validation.requireNonNull(vehicle, "vehicle");
        Validation.requireNonNull(space, "space");
        switch (vehicle) {
            case CAR: return space == SpaceType.CAR;
            case MOTORCYCLE: return space == SpaceType.MOTORCYCLE;
            case SUV_VAN: return space == SpaceType.SUV_VAN;
            case TRUCK_BUS: return space == SpaceType.TRUCK_BUS;
            default: return false;
        }
    }
}
