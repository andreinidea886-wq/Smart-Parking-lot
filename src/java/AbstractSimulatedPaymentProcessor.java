import java.math.BigDecimal;

/** Shared behavior for the prototype's simulated payment processors. */
public abstract class AbstractSimulatedPaymentProcessor implements PaymentProcessor {
    private final PaymentMethod method;

    protected AbstractSimulatedPaymentProcessor(PaymentMethod method) {
        this.method = Validation.requireNonNull(method, "method");
    }

    @Override public final PaymentMethod getMethod() { return method; }

    @Override
    public PaymentResult process(BigDecimal amount, BigDecimal tendered) {
        BigDecimal checkedAmount = Validation.requireNonNull(amount, "amount");
        if (checkedAmount.signum() < 0) {
            throw new IllegalArgumentException("amount cannot be negative");
        }
        if (tendered != null) {
            throw new IllegalArgumentException("Cash tender is only accepted by the cash processor");
        }
        return PaymentResult.approved();
    }
}
