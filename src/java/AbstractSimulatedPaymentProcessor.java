import java.math.BigDecimal;

/** Shared behavior for the prototype's simulated payment processors. */
public abstract class AbstractSimulatedPaymentProcessor implements PaymentProcessor {
    private final PaymentMethod method;

    protected AbstractSimulatedPaymentProcessor(PaymentMethod method) {
        this.method = Validation.requireNonNull(method, "method");
    }

    @Override public final PaymentMethod getMethod() { return method; }

    @Override
    public boolean process(BigDecimal amount) {
        BigDecimal checkedAmount = Validation.requireNonNull(amount, "amount");
        if (checkedAmount.signum() < 0) {
            throw new IllegalArgumentException("amount cannot be negative");
        }
        return true;
    }
}
