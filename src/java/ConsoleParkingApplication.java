import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

/** Coordinates the console demo's parking and payment use cases. */
public final class ConsoleParkingApplication {
    private final ParkingService parkingService;
    private final PaymentService paymentService;

    public ConsoleParkingApplication() {
        ParkingLot lot = new ParkingLot("Console Demo Lot", List.of(
            new ParkingSpace("C-01", "Level 1", SpaceType.CAR),
            new ParkingSpace("M-01", "Level 1", SpaceType.MOTORCYCLE),
            new ParkingSpace("SV-01", "Level 1", SpaceType.SUV_VAN),
            new ParkingSpace("TB-01", "Level 1", SpaceType.TRUCK_BUS)
        ));
        this.parkingService = new ParkingService(lot, 24);
        this.paymentService = new PaymentService("Console demo", new Rate(), List.of(
            new MayaPaymentProcessor(),
            new PayPalPaymentProcessor(),
            new GCashPaymentProcessor(),
            new GoMoPaymentProcessor(),
            new CashPaymentProcessor(),
            new OtherEWalletPaymentProcessor()
        ));
    }

    public ParkingSession parkAndCompleteSession(String plate, VehicleType vehicleType) {
        Vehicle vehicle = Vehicle.create(plate, vehicleType);
        ParkingSession session = parkingService.startSession(vehicle);
        parkingService.endSession(session);
        return session;
    }

    public Payment processPayment(ParkingSession session, PaymentMethod method,
            Function<BigDecimal, BigDecimal> cashTenderInput) {
        if (method == PaymentMethod.CASH) {
            Function<BigDecimal, BigDecimal> input = Validation.requireNonNull(cashTenderInput, "cashTenderInput");
            BigDecimal amountDue = paymentService.getAmountDue(session);
            BigDecimal tendered = Validation.requireNonNull(input.apply(amountDue), "cashTendered");
            return paymentService.process(session, method, tendered);
        }
        return paymentService.process(session, method);
    }

    public String describePaymentResult(Payment payment) {
        Payment checkedPayment = Validation.requireNonNull(payment, "payment");
        if (checkedPayment.getStatus() == PaymentStatus.PAID) {
            return "Payment complete: " + paymentService.issueReceipt(checkedPayment);
        }
        return "Payment was declined. The completed session can be paid again.";
    }
}
