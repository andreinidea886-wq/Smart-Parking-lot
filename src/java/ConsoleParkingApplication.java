import java.math.BigDecimal;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/** Coordinates the integrated console parking, reservation, queue, staff, and payment flow. */
public final class ConsoleParkingApplication {
    private final ParkingLot parkingLot;
    private final ParkingService parkingService;
    private final Attendant attendant;
    private final Administrator administrator;
    private final PaymentService paymentService;
    private final CsvDataStore dataStore;
    private final List<List<String>> savedEvents = new ArrayList<>();
    private final Map<String, String> replayedIncidentIds = new LinkedHashMap<>();
    private final String persistenceMessage;
    private boolean replaying;
    private final List<Driver> drivers = new ArrayList<>();
    private final List<Reservation> reservations = new ArrayList<>();
    private final List<ParkingSession> sessions = new ArrayList<>();
    private final List<WaitingRequest> waitingRequests = new ArrayList<>();
    private final Map<String, String> waitingRequestStatuses = new LinkedHashMap<>();
    private final List<Incident> incidents = new ArrayList<>();

    public ConsoleParkingApplication() {
        this(new CsvDataStore());
    }

    public ConsoleParkingApplication(java.nio.file.Path csvFile) {
        this(new CsvDataStore(csvFile));
    }

    private ConsoleParkingApplication(CsvDataStore dataStore) {
        this.dataStore = dataStore;
        List<List<String>> loadedEvents = new ArrayList<>();
        String loadMessage = "";
        try {
            loadedEvents.addAll(dataStore.load());
        } catch (IOException exception) {
            loadMessage = "Could not load CSV records from " + dataStore.getFile()
                + ". Starting with empty application data. " + exception.getMessage();
        }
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

        int replayedCount = 0;
        int skippedCount = 0;
        replaying = true;
        for (List<String> event : loadedEvents) {
            try {
                replayOperation(event);
                replayedCount++;
            } catch (RuntimeException exception) {
                skippedCount++;
                if (loadMessage.isEmpty()) {
                    loadMessage = "Some saved CSV rows could not be loaded: ";
                }
                loadMessage += exception.getMessage() + "; ";
            }
        }
        replaying = false;
        if (loadMessage.isEmpty()) {
            loadMessage = replayedCount == 0
                ? "No saved CSV records found at " + dataStore.getFile() + ". Starting with empty application data."
                : "Loaded " + replayedCount + " saved operations from " + dataStore.getFile() + ".";
        }
        if (skippedCount > 0) loadMessage += " Skipped " + skippedCount + " invalid row(s).";
        this.persistenceMessage = loadMessage;
    }

    public String getPersistenceMessage() { return persistenceMessage; }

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

        List<String> cashTenders = new ArrayList<>();
        Function<BigDecimal, BigDecimal> recordingCashInput = amountDue -> {
            BigDecimal tendered = Validation.requireNonNull(
                cashTenderInput.apply(amountDue), "cashTendered");
            cashTenders.add(tendered.toPlainString());
            return tendered;
        };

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

        Payment primaryPayment = processPayment(session, checkedPaymentMethod, recordingCashInput);
        Payment waitingPayment = processPayment(waitingSession, checkedPaymentMethod, recordingCashInput);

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
        recordOperation(List.of("RUN", checkedDriverName, checkedDriverContact, checkedPlate,
            checkedWaitingDriverName, checkedWaitingDriverContact, checkedWaitingPlate,
            checkedVehicleType.name(), checkedPolicy.getClass().getSimpleName(),
            checkedPaymentMethod.name(), String.join("~", cashTenders)));
        return results;
    }

    /** Returns a staff snapshot built directly from the application's shared domain objects. */
    public List<String> getStaffStatusReport() {
        return buildCurrentStaffStatusReport();
    }

    private List<String> buildCurrentStaffStatusReport() {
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
        recordOperation(List.of("UPDATE_SPACE", space.getId(), status.name()));
    }

    /** Resolves an incident through the application and administrator classes. */
    public void resolveIncident(String incidentId, String resolutionNote) {
        String checkedId = Validation.requireText(incidentId, "incidentId");
        Incident incident = incidents.stream().filter(item -> item.getId().equals(checkedId)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Incident was not found: " + checkedId));
        administrator.resolveIncident(incident, resolutionNote);
        recordOperation(List.of("RESOLVE_INCIDENT", incident.getId(), resolutionNote));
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
        recordOperation(List.of("REPORT_INCIDENT", incident.getId(), details,
            space == null ? "" : space.getId()));
        return incident;
    }

    private void recordOperation(List<String> event) {
        if (replaying) return;
        savedEvents.add(event);
        try {
            dataStore.save(savedEvents);
        } catch (IOException exception) {
            savedEvents.remove(savedEvents.size() - 1);
            throw new IllegalStateException("Could not save parking records to CSV file "
                + dataStore.getFile() + ": " + exception.getMessage(), exception);
        }
    }

    private void replayOperation(List<String> event) {
        String type = event.get(0);
        if (type.equals("RUN")) {
            replayMainFlow(event);
        } else if (type.equals("UPDATE_SPACE")) {
            updateSpaceStatus(event.get(1), SpaceStatus.valueOf(event.get(2)));
        } else if (type.equals("REPORT_INCIDENT")) {
            Incident incident = reportIncident(event.get(2), event.get(3));
            replayedIncidentIds.put(event.get(1), incident.getId());
        } else if (type.equals("RESOLVE_INCIDENT")) {
            String currentId = replayedIncidentIds.getOrDefault(event.get(1), event.get(1));
            resolveIncident(currentId, event.get(2));
        } else {
            throw new IllegalArgumentException("Unsupported saved event type: " + type);
        }
    }

    private void replayMainFlow(List<String> event) {
        Map<String, Supplier<ReservationPolicy>> policies = Map.of(
            "DefaultReservationPolicy", DefaultReservationPolicy::new,
            "ShortGraceReservationPolicy", ShortGraceReservationPolicy::new,
            "ExtendedGraceReservationPolicy", ExtendedGraceReservationPolicy::new,
            "OneHourMaximumReservationPolicy", OneHourMaximumReservationPolicy::new
        );
        Supplier<ReservationPolicy> policyFactory = policies.get(event.get(8));
        if (policyFactory == null) {
            throw new IllegalArgumentException("Unknown saved reservation policy: " + event.get(8));
        }
        String tenderText = event.get(10);
        List<String> tenders = tenderText.isEmpty() ? List.of() : List.of(tenderText.split("~", -1));
        int[] tenderIndex = {0};
        runMainFlow(event.get(1), event.get(2), event.get(3), event.get(4), event.get(5), event.get(6),
            VehicleType.valueOf(event.get(7)), policyFactory.get(), PaymentMethod.valueOf(event.get(9)), amountDue -> {
                if (tenderIndex[0] >= tenders.size()) {
                    throw new IllegalStateException("Saved cash tender history is incomplete");
                }
                return new BigDecimal(tenders.get(tenderIndex[0]++));
            });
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
