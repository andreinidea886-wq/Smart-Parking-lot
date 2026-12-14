import java.math.BigDecimal;

/** Strategy interface for processing one selectable payment method. */
public interface PaymentProcessor {
    PaymentMethod getMethod();
    PaymentResult process(BigDecimal amount, BigDecimal tendered);
}
