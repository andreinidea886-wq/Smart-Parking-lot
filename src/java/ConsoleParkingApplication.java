import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** Coordinates the integrated console parking, reservation, queue, staff, and payment flow. */
public final class ConsoleParkingApplication {
    private final ParkingLot parkingLot;
    private final ParkingService parkingService;
    private final Attendant attendant;
    private final Administrator administrator;
    private final PaymentService paymentService;
    private final List<Driver> drivers = new ArrayList<>();
    private final List<Reservation> reservations = new ArrayList<>();
    private final List<ParkingSession> sessions = new ArrayList<>();
    private final List<WaitingRequest> waitingRequests = new ArrayList<>();
    private final Map<String, String> waitingRequestStatuses = new LinkedHashMap<>();
    private final List<Incident> incidents = new ArrayList<>();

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
        String checkedDriverName = Validation.requireText(driverName, "driverName");
        String checkedDriverContact = Validation.requireText(driverContact, "driverContact");
        String checkedWaitingDriverName = Validation.requireText(waitingDriverName, "waitingDriverName");
        String checkedWaitingDriverContact = Validation.requireText(waitingDriverContact, "waitingDriverContact");
        VehicleType checkedVehicleType = Validation.requireNonNull(vehicleType, "vehicleType");
        ReservationPolicy checkedPolicy = Validation.requireNonNull(reservationPolicy, "reservationPolicy");
        PaymentMethod checkedPaymentMethod = Validation.requireNonNull(paymentMethod, "paymentMethod");
        if (checkedPaymentMethod == PaymentMethod.CASH) {
            Validation.requireNonNull(cashTenderInput, "cashTenderInput");
        }
        ensurePlateIsAvailable(checkedPlate);
        ensurePlateIsAvailable(checkedWaitingPlate);
        if (parkingLot.availableSpaces(checkedVehicleType).isEmpty()) {
            throw new IllegalStateException("No compatible space is available for " + checkedVehicleType);
        }

        Driver driver = createDriver(checkedDriverName, checkedDriverContact, checkedPlate, checkedVehicleType);
        Vehicle vehicle = driver.getVehicles().get(0);
        Driver waitingDriver = createDriver(checkedWaitingDriverName, checkedWaitingDriverContact,
            checkedWaitingPlate, checkedVehicleType);
        Vehicle waitingVehicle = waitingDriver.getVehicles().get(0);
        attendant.assistDriver(driver);
        attendant.assistDriver(waitingDriver);

        ReservationService reservationService = new ReservationService(
            parkingLot, Duration.ofHours(2), checkedPolicy);
        Reservation reservation = reservationService.reserve(driver, vehicle);
        reservations.add(reservation);
        ParkingSession session = attendant.recordReservedEntry(reservation);
        sessions.add(session);
        WaitingRequest waitingRequest = parkingService.joinWaitingQueue(waitingDriver.getName(), waitingVehicle);
        waitingRequests.add(waitingRequest);
        waitingRequestStatuses.put(waitingRequest.getId(), "Waiting");
        Incident capacityIncident = new Incident("INC-" + UUID.randomUUID(), "Capacity reached",
            "No compatible space was available; the second driver joined the FIFO waiting queue.",
            null, Instant.now());
        incidents.add(capacityIncident);

        attendant.recordExit(session);
        reservation.complete();
        if (!waitingRequest.hasOffer()) {
            throw new IllegalStateException("The released compatible space was not offered to the waiting driver");
        }
        waitingRequestStatuses.put(waitingRequest.getId(), "Offered");

        ParkingSession waitingSession = attendant.recordWaitingEntry(waitingRequest.getId());
        sessions.add(waitingSession);
        waitingRequestStatuses.put(waitingRequest.getId(), "Claimed");
        attendant.recordExit(waitingSession);
        waitingRequestStatuses.put(waitingRequest.getId(), "Completed");
        administrator.resolveIncident(capacityIncident,
            "A compatible space was released and assigned to the waiting driver through FIFO.");

        Payment primaryPayment = processPayment(session, checkedPaymentMethod, cashTenderInput);
        Payment waitingPayment = processPayment(waitingSession, checkedPaymentMethod, cashTenderInput);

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

    /** Returns a staff snapshot built directly from the application's shared domain objects. */
    public List<String> getStaffStatusReport() {
        List<String> report = new ArrayList<>();
        report.add("Staff status — " + parkingLot.getName());
        report.add("Capacity: " + parkingLot.getOccupiedCount() + " occupied / " + parkingLot.getCapacity() + " total");
        report.add("Drivers:");
        if (drivers.isEmpty()) report.add("  No drivers registered.");
        for (Driver driver : drivers) {
            report.add("  " + driver.getName() + " | " + driver.getContact() + " | "
                + driver.getVehicles().size() + " registered vehicle(s)");
        }
        report.add("Parking spaces:");
        for (ParkingSpace space : parkingLot.getSpaces()) {
            report.add("  " + space.getId() + " | " + space.getType() + " | " + space.getStatus());
        }
        report.add("Reservations:");
        if (reservations.isEmpty()) report.add("  No reservations recorded.");
        for (Reservation reservation : reservations) {
            report.add("  " + reservation.getReference() + " | " + reservation.getPlate() + " | "
                + reservation.getSpace().getId() + " | " + reservation.getStatus());
        }
        report.add("Parking sessions:");
        if (sessions.isEmpty()) report.add("  No parking sessions recorded.");
        for (ParkingSession session : sessions) {
            report.add("  " + session.getVehicle().getPlate() + " | " + session.getSpace().getId()
                + " | " + session.getStatus());
        }
        report.add("FIFO queue:");
        if (waitingRequests.isEmpty()) report.add("  No queue requests recorded.");
        for (WaitingRequest request : waitingRequests) {
            report.add("  " + request.getId() + " | " + request.getDriverName() + " | "
                + request.getVehicle().getPlate() + " | "
                + waitingRequestStatuses.getOrDefault(request.getId(), "Waiting"));
        }
        report.add("Payments:");
        if (paymentService.getPayments().isEmpty()) report.add("  No payments recorded.");
        for (Payment payment : paymentService.getPayments()) {
            report.add("  " + payment.getReference() + " | PHP " + payment.getAmount() + " | "
                + payment.getMethod() + " | " + payment.getStatus());
        }
        report.add("Incidents:");
        if (incidents.isEmpty()) report.add("  No incidents recorded.");
        for (Incident incident : incidents) {
            report.add("  " + incident.getId() + " | " + incident.getType() + " | " + incident.getStatus());
        }
        return report;
    }

    /** Changes a space through the application and administrator classes. */
    public void updateSpaceStatus(String spaceId, SpaceStatus status) {
        String checkedId = Validation.requireText(spaceId, "spaceId");
        ParkingSpace space = parkingLot.getSpaces().stream()
            .filter(candidate -> candidate.getId().equalsIgnoreCase(checkedId)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Parking space was not found: " + checkedId));
        administrator.updateSpace(space, Validation.requireNonNull(status, "status"));
    }

    /** Resolves an incident through the application and administrator classes. */
    public void resolveIncident(String incidentId, String resolutionNote) {
        String checkedId = Validation.requireText(incidentId, "incidentId");
        Incident incident = incidents.stream().filter(item -> item.getId().equals(checkedId)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Incident was not found: " + checkedId));
        administrator.resolveIncident(incident, resolutionNote);
    }

    /** Records a staff-reported incident in the same state shown by the staff view. */
    public Incident reportIncident(String details, String spaceId) {
        ParkingSpace space = null;
        if (spaceId != null && !spaceId.trim().isEmpty()) {
            String checkedSpaceId = Validation.requireText(spaceId, "spaceId");
            space = parkingLot.getSpaces().stream()
                .filter(candidate -> candidate.getId().equalsIgnoreCase(checkedSpaceId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Parking space was not found: " + checkedSpaceId));
        }
        Incident incident = new Incident("INC-" + UUID.randomUUID(), "Staff reported issue",
            details, space, Instant.now());
        incidents.add(incident);
        return incident;
    }

    private Driver createDriver(String name, String contact, String plate, VehicleType type) {
        Driver driver = new Driver("DRV-" + UUID.randomUUID(), name, contact);
        driver.addVehicle(Vehicle.create(plate, type));
        drivers.add(driver);
        return driver;
    }

    private void ensurePlateIsAvailable(String plate) {
        boolean duplicatePlate = drivers.stream()
            .flatMap(driver -> driver.getVehicles().stream())
            .anyMatch(vehicle -> vehicle.getPlate().equalsIgnoreCase(plate));
        if (duplicatePlate) {
            throw new IllegalArgumentException("A vehicle with plate " + plate + " is already registered");
        }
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
