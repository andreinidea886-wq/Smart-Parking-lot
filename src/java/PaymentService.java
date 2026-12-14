import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Calculates and records payments for completed parking sessions.
 */
public class PaymentService {
    private final String provider;
    private final FeePolicy feePolicy;
    private final Map<PaymentMethod, PaymentProcessor> paymentProcessors;
    private final List<Payment> payments;
    private final Set<ParkingSession> paidSessions;

    public PaymentService(String provider, FeePolicy feePolicy, List<PaymentProcessor> paymentProcessors) {
        this.provider = Validation.requireText(provider, "provider");
        this.feePolicy = Validation.requireNonNull(feePolicy, "feePolicy");
        List<PaymentProcessor> checkedProcessors = Validation.requireNonNull(paymentProcessors, "paymentProcessors");
        if (checkedProcessors.isEmpty()) {
            throw new IllegalArgumentException("At least one payment processor is required");
        }
        this.paymentProcessors = new EnumMap<>(PaymentMethod.class);
        for (PaymentProcessor processor : checkedProcessors) {
            PaymentProcessor checkedProcessor = Validation.requireNonNull(processor, "paymentProcessor");
            PaymentMethod method = Validation.requireNonNull(checkedProcessor.getMethod(), "processor method");
            if (this.paymentProcessors.putIfAbsent(method, checkedProcessor) != null) {
                throw new IllegalArgumentException("A processor is already registered for " + method);
            }
        }
        this.payments = new ArrayList<>();
        this.paidSessions = Collections.newSetFromMap(new IdentityHashMap<>());
    }

    public String getProvider() { return provider; }

    public List<Payment> getPayments() {
        return Collections.unmodifiableList(payments);
    }

    public Payment process(ParkingSession session, PaymentMethod method) {
        return process(session, method, null);
    }

    public BigDecimal getAmountDue(ParkingSession session) {
        ParkingSession checkedSession = Validation.requireNonNull(session, "session");
        if (checkedSession.getStatus() != SessionStatus.COMPLETED || checkedSession.getEndedAt() == null) {
            throw new IllegalStateException("Close the parking session before payment");
        }
        return feePolicy.calculateFee(checkedSession.getVehicle(),
            Duration.between(checkedSession.getStartedAt(), checkedSession.getEndedAt()));
    }

    public Payment process(ParkingSession session, PaymentMethod method, BigDecimal tendered) {
        ParkingSession checkedSession = Validation.requireNonNull(session, "session");
        PaymentMethod checkedMethod = Validation.requireNonNull(method, "method");
        if (checkedSession.getStatus() != SessionStatus.COMPLETED || checkedSession.getEndedAt() == null) {
            throw new IllegalStateException("Close the parking session before payment");
        }
        if (paidSessions.contains(checkedSession)) {
            throw new IllegalStateException("This parking session has already been paid");
        }
        PaymentProcessor processor = paymentProcessors.get(checkedMethod);
        if (processor == null) {
            throw new IllegalArgumentException("No processor is configured for " + checkedMethod);
        }
        BigDecimal amount = getAmountDue(checkedSession);
        Payment payment = new Payment(UUID.randomUUID().toString(), amount, checkedMethod);
        PaymentResult result = processor.process(amount, tendered);
        payment.recordResult(result.isSuccessful(), Instant.now());
        if (result.getCashTendered() != null) {
            payment.recordCashTendered(result.getCashTendered());
        }
        payments.add(payment);
        if (payment.getStatus() == PaymentStatus.PAID) {
            paidSessions.add(checkedSession);
        }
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
