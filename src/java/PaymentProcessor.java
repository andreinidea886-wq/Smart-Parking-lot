import java.math.BigDecimal;

/** Strategy interface for processing one selectable payment method. */
public interface PaymentProcessor {
    PaymentMethod getMethod();
    boolean process(BigDecimal amount);
}
