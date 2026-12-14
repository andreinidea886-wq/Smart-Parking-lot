import java.math.BigDecimal;

/** Result returned by a payment processor, including cash tender when applicable. */
public final class PaymentResult {
    private final boolean successful;
    private final BigDecimal cashTendered;

    private PaymentResult(boolean successful, BigDecimal cashTendered) {
        this.successful = successful;
        this.cashTendered = cashTendered;
    }

    public static PaymentResult approved() {
        return new PaymentResult(true, null);
    }

    public static PaymentResult declined() {
        return new PaymentResult(false, null);
    }

    public static PaymentResult cashApproved(BigDecimal cashTendered) {
        return new PaymentResult(true, Validation.requireNonNull(cashTendered, "cashTendered"));
    }

    public boolean isSuccessful() { return successful; }
    public BigDecimal getCashTendered() { return cashTendered; }
}
