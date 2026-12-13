import java.math.BigDecimal;
import java.time.Duration;

/** Defines how a vehicle and parking duration are converted into a fee. */
public interface FeePolicy {
    BigDecimal calculateFee(Vehicle vehicle, Duration duration);
}
