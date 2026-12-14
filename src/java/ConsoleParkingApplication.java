import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/** Coordinates the integrated console parking, reservation, queue, staff, and payment flow. */
public final class ConsoleParkingApplication {
    private final ParkingLot parkingLot;
    private final ParkingService parkingService;
    private final Attendant attendant;
    private final Administrator administrator;
    private final PaymentService paymentService;

    public ConsoleParkingApplication() {
        this.parkingLot = new ParkingLot("Console Demo Lot", List.of(
            new ParkingSpace("C-01", "Level 1", SpaceType.CAR),
            new ParkingSpace("M-01", "Level 1", SpaceType.MOTORCYCLE),
            new ParkingSpace("SV-01", "Level 1", SpaceType.SUV_VAN),
            new ParkingSpace("TB-01", "Level 1", SpaceType.TRUCK_BUS)
        ));
        this.parkingService = new ParkingService(parkingLot, 24);
        this.attendant = new Attendant("AT-CONSOLE", "Console Attendant", "attendant@parkside.test", parkingService);
        this.administrator = new Administrator("ADMIN-CONSOLE", "Console Administrator",
            "admin@parkside.test", "Facility Manager");
        this.paymentService = new PaymentService("Console demo", new Rate(), List.of(
            new MayaPaymentProcessor(),
            new PayPalPaymentProcessor(),
            new GCashPaymentProcessor(),
            new GoMoPaymentProcessor(),
            new CashPaymentProcessor(),
            new OtherEWalletPaymentProcessor()
        ));
    }

    /** Runs a reserved park, FIFO wait, staff checkout, and payment flow. */
    public List<String> runMainFlow(String driverName, String driverContact, String plate,
            String waitingDriverName, String waitingDriverContact, String waitingPlate,
            VehicleType vehicleType, ReservationPolicy reservationPolicy, PaymentMethod paymentMethod,
            Function<BigDecimal, BigDecimal> cashTenderInput) {
        String checkedPlate = Validation.requireText(plate, "plate");
        String checkedWaitingPlate = Validation.requireText(waitingPlate, "waitingPlate");
        if (checkedPlate.equalsIgnoreCase(checkedWaitingPlate)) {
            throw new IllegalArgumentException("The waiting vehicle must have a different plate");
        }
        Driver driver = createDriver(driverName, driverContact, plate, vehicleType);
        Vehicle vehicle = driver.getVehicles().get(0);
        Driver waitingDriver = createDriver(waitingDriverName, waitingDriverContact, checkedWaitingPlate, vehicleType);
        Vehicle waitingVehicle = waitingDriver.getVehicles().get(0);
        attendant.assistDriver(driver);
        attendant.assistDriver(waitingDriver);

        ReservationService reservationService = new ReservationService(
            parkingLot, Duration.ofHours(2), Validation.requireNonNull(reservationPolicy, "reservationPolicy"));
        Reservation reservation = reservationService.reserve(driver, vehicle);
        ParkingSession session = attendant.recordReservedEntry(reservation);
        WaitingRequest waitingRequest = parkingService.joinWaitingQueue(waitingDriver.getName(), waitingVehicle);
        Incident capacityIncident = new Incident("INC-" + UUID.randomUUID(), "Capacity reached",
            "No compatible space was available; the second driver joined the FIFO waiting queue.",
            null, Instant.now());

        attendant.recordExit(session);
        reservation.complete();
        if (!waitingRequest.hasOffer()) {
            throw new IllegalStateException("The released compatible space was not offered to the waiting driver");
        }

        ParkingSession waitingSession = attendant.recordWaitingEntry(waitingRequest.getId());
        attendant.recordExit(waitingSession);
        administrator.resolveIncident(capacityIncident,
            "A compatible space was released and assigned to the waiting driver through FIFO.");

        Payment primaryPayment = processPayment(session, paymentMethod, cashTenderInput);
        Payment waitingPayment = processPayment(waitingSession, paymentMethod, cashTenderInput);

        List<String> results = new ArrayList<>();
        results.add("Driver " + driver.getName() + " registered vehicle " + vehicle.getPlate() + ".");
        results.add("Reservation " + reservation.getReference() + " used "
            + reservation.getSpace().getId() + " and policy " + reservationPolicy.getClass().getSimpleName() + ".");
        results.add("Attendant " + attendant.getName() + " checked in and checked out the reserved session.");
        results.add("FIFO request " + waitingRequest.getId() + " received space "
            + waitingSession.getSpace().getId() + " for " + waitingDriver.getName() + ".");
        results.add("Administrator resolved incident " + capacityIncident.getId() + ".");
        results.add(describePaymentResult(primaryPayment));
        results.add(describePaymentResult(waitingPayment));
        return results;
    }

    private Driver createDriver(String name, String contact, String plate, VehicleType type) {
        Driver driver = new Driver("DRV-" + UUID.randomUUID(), name, contact);
        driver.addVehicle(Vehicle.create(plate, type));
        return driver;
    }

    private Payment processPayment(ParkingSession session, PaymentMethod method,
            Function<BigDecimal, BigDecimal> cashTenderInput) {
        if (method != PaymentMethod.CASH) {
            return paymentService.process(session, method);
        }

        Function<BigDecimal, BigDecimal> input = Validation.requireNonNull(cashTenderInput, "cashTenderInput");
        BigDecimal amountDue = paymentService.getAmountDue(session);
        Payment payment = paymentService.process(session, method,
            Validation.requireNonNull(input.apply(amountDue), "cashTendered"));
        while (payment.getStatus() != PaymentStatus.PAID) {
            amountDue = paymentService.getAmountDue(session);
            payment = paymentService.process(session, method,
                Validation.requireNonNull(input.apply(amountDue), "cashTendered"));
        }
        return payment;
    }

    private String describePaymentResult(Payment payment) {
        Payment checkedPayment = Validation.requireNonNull(payment, "payment");
        if (checkedPayment.getStatus() == PaymentStatus.PAID) {
            return "Payment complete: " + paymentService.issueReceipt(checkedPayment);
        }
        return "Payment was declined. The completed session can be paid again.";
    }
}
