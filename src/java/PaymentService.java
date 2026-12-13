import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Calculates and records payments for completed parking sessions.
 */
public class PaymentService {
    private final String provider;
    private final FeePolicy feePolicy;
    private final List<Payment> payments;
    private final Set<ParkingSession> paidSessions;

    public PaymentService(String provider, FeePolicy feePolicy) {
        this.provider = Validation.requireText(provider, "provider");
        this.feePolicy = Validation.requireNonNull(feePolicy, "feePolicy");
        this.payments = new ArrayList<>();
        this.paidSessions = Collections.newSetFromMap(new IdentityHashMap<>());
    }

    public String getProvider() { return provider; }

    public List<Payment> getPayments() {
        return Collections.unmodifiableList(payments);
    }

    public Payment process(ParkingSession session, PaymentMethod method) {
        ParkingSession checkedSession = Validation.requireNonNull(session, "session");
        PaymentMethod checkedMethod = Validation.requireNonNull(method, "method");
        if (checkedSession.getStatus() != SessionStatus.COMPLETED || checkedSession.getEndedAt() == null) {
            throw new IllegalStateException("Close the parking session before payment");
        }
        if (paidSessions.contains(checkedSession)) {
            throw new IllegalStateException("This parking session has already been paid");
        }
        BigDecimal amount = feePolicy.calculateFee(checkedSession.getVehicle(),
            Duration.between(checkedSession.getStartedAt(), checkedSession.getEndedAt()));
        Payment payment = new Payment(UUID.randomUUID().toString(), amount, checkedMethod);
        payment.recordResult(true, Instant.now());
        payments.add(payment);
        paidSessions.add(checkedSession);
        return payment;
    }

    public String issueReceipt(Payment payment) {
        Payment checkedPayment = Validation.requireNonNull(payment, "payment");
        if (checkedPayment.getStatus() != PaymentStatus.PAID) {
            throw new IllegalStateException("A receipt can only be issued for a paid payment");
        }
        return checkedPayment.receipt();
    }
}
