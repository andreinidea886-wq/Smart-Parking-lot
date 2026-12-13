import java.time.Duration;
import java.math.BigDecimal;

/**
 * Hourly fee policy that charges each started hour, with a one-hour minimum.
 */
public class Rate implements FeePolicy {
    @Override
    public BigDecimal calculateFee(Vehicle vehicle, Duration duration) {
        Vehicle checkedVehicle = Validation.requireNonNull(vehicle, "vehicle");
        Duration checkedDuration = Validation.requireNonNull(duration, "duration");
        if (checkedDuration.isNegative()) {
            throw new IllegalArgumentException("duration cannot be negative");
        }
        long seconds = checkedDuration.getSeconds();
        boolean partialHour = seconds % 3600 != 0 || checkedDuration.getNano() != 0;
        long hours = Math.max(1, seconds / 3600 + (partialHour ? 1 : 0));
        BigDecimal hourlyAmount = Validation.requireNonNull(checkedVehicle.getHourlyRate(), "hourlyRate");
        if (hourlyAmount.signum() < 0) {
            throw new IllegalArgumentException("hourlyRate cannot be negative");
        }
        return hourlyAmount.multiply(BigDecimal.valueOf(hours));
    }
}
