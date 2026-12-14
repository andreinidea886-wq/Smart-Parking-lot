import java.math.BigDecimal;

/** Processes cash payments and determines whether the tender covers the amount due. */
public final class CashPaymentProcessor implements PaymentProcessor {
    @Override public PaymentMethod getMethod() { return PaymentMethod.CASH; }

    @Override
    public PaymentResult process(BigDecimal amount, BigDecimal tendered) {
        BigDecimal checkedAmount = Validation.requireNonNull(amount, "amount");
        BigDecimal checkedTendered = Validation.requireNonNull(tendered, "cashTendered");
        if (checkedAmount.signum() < 0) {
            throw new IllegalArgumentException("amount cannot be negative");
        }
        if (checkedTendered.signum() < 0) {
            throw new IllegalArgumentException("Cash tendered cannot be negative");
        }
        return checkedTendered.compareTo(checkedAmount) >= 0
            ? PaymentResult.cashApproved(checkedTendered)
            : PaymentResult.declined();
    }
}
