import java.math.BigDecimal;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/** Small dependency-free checks for the parking domain classes. */
public final class CoreClassesTest {
    private static int checks;

    private CoreClassesTest() { }

    public static void main(String[] args) throws IOException {
        testCsvDataStore();
        testApplicationCsvPersistence();
        testValidation();
        testCompatibilityPolicy();
        testVehicle();
        testVehicleSubclasses();
        testParkingSpace();
        testParkingLot();
        testParkingServiceAndSession();
        testDriver();
        testAdministratorAndIncident();
        testAttendant();
        testReservationAndService();
        testRate();
        testPaymentAndService();
        testEnums();
        System.out.println("Passed " + checks + " checks.");
    }

    private static void testCsvDataStore() throws IOException {
        Path directory = Files.createTempDirectory("spls-csv-test");
        Path file = directory.resolve("parking-records.csv");
        CsvDataStore store = new CsvDataStore(file);
        try {
            check(store.load().isEmpty(), "missing CSV file starts with empty saved records");
            List<String> event = Arrays.asList("REPORT_INCIDENT", "R,1", "Incident: \"gate\"\nneeds repair",
                "Currency: PHP 50", "", "", "", "", "", "", "");
            store.save(List.of(event));
            check(store.load().get(0).equals(event),
                "CSV event rows round-trip commas, quotes, and newlines");

            Files.write(file, Arrays.asList("damaged,header", "broken row"));
            try {
                store.load();
                throw new AssertionError("Expected a clear error for a damaged CSV header");
            } catch (IOException exception) {
                check(exception.getMessage().contains("header"), "damaged CSV reports a clear header error");
            }
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(directory);
        }
    }

    private static void testApplicationCsvPersistence() throws IOException {
        Path directory = Files.createTempDirectory("spls-app-csv-test");
        Path file = directory.resolve("parking-records.csv");
        try {
            ConsoleParkingApplication firstRun = new ConsoleParkingApplication(file);
            check(firstRun.getPersistenceMessage().contains("No saved CSV records found"),
                "application explains the missing CSV on a first run");
            firstRun.runMainFlow("CSV Driver", "csv-driver@example.test", "CSV-100",
                "CSV Waiting Driver", "csv-waiter@example.test", "CSV-200",
                VehicleType.CAR, new DefaultReservationPolicy(), PaymentMethod.GCASH, amount -> amount);
            firstRun.runMainFlow("Cash CSV Driver", "cash-csv-driver@example.test", "CSV-300",
                "Cash CSV Waiting Driver", "cash-csv-waiter@example.test", "CSV-400",
                VehicleType.MOTORCYCLE, new ExtendedGraceReservationPolicy(), PaymentMethod.CASH,
                amount -> amount);
            firstRun.updateSpaceStatus("M-01", SpaceStatus.OUT_OF_SERVICE);
            Incident incident = firstRun.reportIncident("Gate needs inspection", "C-01");
            firstRun.resolveIncident(incident.getId(), "Inspection completed");

            ConsoleParkingApplication nextRun = new ConsoleParkingApplication(file);
            check(nextRun.getPersistenceMessage().contains("Loaded 5 saved operations"),
                "application reports the number of CSV operations restored");
            String report = String.join("\n", nextRun.getStaffStatusReport());
            check(report.contains("CSV-100") && report.contains("CSV-200"),
                "application reloads driver vehicles from CSV events");
            check(report.contains("CSV-100 | C-01 | COMPLETED"),
                "application reloads reservation and session records from CSV events");
            check(report.contains("GCASH | PAID"),
                "application reloads payment records from CSV events");
            check(report.contains("CASH | PAID"),
                "application reloads cash payments and recorded tenders from CSV events");
            check(report.contains("M-01 | MOTORCYCLE | OUT_OF_SERVICE"),
                "application replays staff space-status changes from CSV events");
            check(report.contains("Staff reported issue | RESOLVED"),
                "application reloads and resolves incident records from CSV events");

            Files.write(file, Arrays.asList("damaged,header"));
            ConsoleParkingApplication damagedFileRun = new ConsoleParkingApplication(file);
            check(damagedFileRun.getPersistenceMessage().contains("Could not load CSV records")
                    && String.join("\n", damagedFileRun.getStaffStatusReport()).contains("No drivers registered."),
                "application handles damaged CSV with a clear message and empty startup data");
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(directory);
        }
    }
    private static void testValidation() {
        check("text".equals(Validation.requireText(" text ", "value")), "text is trimmed");
        expectThrows(IllegalArgumentException.class,
            () -> Validation.requireText("  ", "value"));
        expectThrows(IllegalArgumentException.class,
            () -> Validation.requireNonNull(null, "value"));
        expectThrows(IllegalArgumentException.class,
            () -> Validation.requirePositive(0, "value"));
        expectThrows(IllegalArgumentException.class,
            () -> Validation.requireNotFuture(Instant.now().plusSeconds(60), "time"));
    }

    private static void testCompatibilityPolicy() {
        check(CompatibilityPolicy.isCompatible(VehicleType.CAR, SpaceType.CAR),
            "car uses car space");
        check(!CompatibilityPolicy.isCompatible(VehicleType.CAR, SpaceType.TRUCK_BUS),
            "car cannot use truck or bus space");
        check(!CompatibilityPolicy.isCompatible(VehicleType.SUV_VAN, SpaceType.CAR),
            "SUV/Van cannot use car space");
        expectThrows(IllegalArgumentException.class,
            () -> CompatibilityPolicy.isCompatible(null, SpaceType.CAR));
    }

    private static void testVehicle() {
        Vehicle vehicle = Vehicle.create("ABC-123", VehicleType.CAR);
        check("ABC-123".equals(vehicle.getPlate()), "vehicle plate is stored");
        check(vehicle.isCompatible(new ParkingSpace("S-1", "L1", SpaceType.CAR)),
            "vehicle reports compatible space");
        check(!vehicle.isCompatible(null), "null space is incompatible");
        expectThrows(IllegalArgumentException.class,
            () -> Vehicle.create(" ", VehicleType.CAR));
        expectThrows(IllegalArgumentException.class,
            () -> Vehicle.create("ABC-123", null));
    }

    private static void testVehicleSubclasses() {
        VehicleType[] types = {
            VehicleType.CAR,
            VehicleType.MOTORCYCLE,
            VehicleType.SUV_VAN,
            VehicleType.TRUCK_BUS
        };
        Class<?>[] expectedClasses = {Car.class, Motorcycle.class, SuvVan.class, TruckBus.class};
        SpaceType[] compatibleSpaces = {
            SpaceType.CAR,
            SpaceType.MOTORCYCLE,
            SpaceType.SUV_VAN,
            SpaceType.TRUCK_BUS
        };
        BigDecimal[] hourlyRates = {
            BigDecimal.valueOf(50),
            BigDecimal.valueOf(25),
            BigDecimal.valueOf(75),
            BigDecimal.valueOf(100)
        };

        for (int index = 0; index < types.length; index++) {
            Vehicle vehicle = Vehicle.create("TYPE-" + index, types[index]);
            check(vehicle.getClass() == expectedClasses[index],
                types[index] + " factory call creates its subclass");
            check(vehicle.getType() == types[index],
                types[index] + " reports its vehicle type");
            check(vehicle.getRequiredSpaceType() == compatibleSpaces[index],
                types[index] + " supplies its compatible space type");

            ParkingSpace matchingSpace = new ParkingSpace(
                "MATCH-" + index, "L1", compatibleSpaces[index]);
            check(vehicle.isCompatible(matchingSpace),
                types[index] + " accepts its matching space");

            ParkingSpace otherSpace = new ParkingSpace(
                "OTHER-" + index, "L1", compatibleSpaces[(index + 1) % compatibleSpaces.length]);
            check(!vehicle.isCompatible(otherSpace),
                types[index] + " rejects a different space type");

            BigDecimal expectedFee = hourlyRates[index].multiply(BigDecimal.valueOf(2));
            check(new Rate().calculateFee(vehicle, Duration.ofHours(2)).compareTo(expectedFee) == 0,
                types[index] + " calculates a two-hour fee through the shared call");
        }
    }

    private static void testParkingSpace() {
        ParkingSpace space = new ParkingSpace("S-1", "L1", SpaceType.CAR);
        check(space.getStatus() == SpaceStatus.AVAILABLE, "new space is available");
        space.reserve();
        check(space.getStatus() == SpaceStatus.RESERVED, "reserve changes space status");
        space.occupy();
        space.release();
        check(space.getStatus() == SpaceStatus.AVAILABLE, "release makes space available");
        space.setOutOfService();
        expectThrows(IllegalStateException.class, space::release);
        expectThrows(IllegalArgumentException.class,
            () -> new ParkingSpace("S-2", "L1", SpaceType.CAR, null));
    }

    private static void testParkingLot() {
        ParkingSpace standard = new ParkingSpace("S-1", "L1", SpaceType.CAR);
        ParkingLot lot = new ParkingLot("Main", Arrays.asList(standard));
        check(lot.getCapacity() == 1, "lot capacity is number of spaces");
        check(lot.availableSpaces(VehicleType.CAR).size() == 1,
            "lot finds compatible available space");
        check(lot.assignSpace(Vehicle.create("ABC-123", VehicleType.CAR)) == standard,
            "lot assigns compatible space");
        check(lot.getOccupiedCount() == 0, "reserved space is not counted as occupied");
        expectThrows(IllegalArgumentException.class,
            () -> new ParkingLot("Empty", List.of()));
        expectThrows(IllegalArgumentException.class,
            () -> new ParkingLot("Duplicate", Arrays.asList(
                new ParkingSpace("D-1", "L1", SpaceType.CAR),
                new ParkingSpace("D-1", "L2", SpaceType.SUV_VAN))));
    }

    private static void testParkingServiceAndSession() {
        ParkingSpace space = new ParkingSpace("S-1", "L1", SpaceType.CAR);
        ParkingLot lot = new ParkingLot("Main", List.of(space));
        ParkingService service = new ParkingService(lot, 24);
        ParkingSession session = service.startSession(Vehicle.create("ABC-123", VehicleType.CAR));
        check(session.getStatus() == SessionStatus.ACTIVE, "started session is active");
        check(space.getStatus() == SpaceStatus.OCCUPIED, "starting session occupies space");
        check(!session.duration().isNegative(), "session duration is non-negative");
        service.endSession(session);
        check(session.getStatus() == SessionStatus.COMPLETED, "ended session is completed");
        check(space.getStatus() == SpaceStatus.AVAILABLE, "ending session releases space");
        expectThrows(IllegalStateException.class, () -> service.endSession(session));
        expectThrows(IllegalArgumentException.class,
            () -> new ParkingService(lot, 0));
        expectThrows(IllegalArgumentException.class,
            () -> service.startSession(Vehicle.create("EV-1", VehicleType.SUV_VAN), space));
    }

    private static void testDriver() {
        Driver driver = new Driver("D-1", "Ari", "ari@example.test");
        Vehicle vehicle = Vehicle.create("ABC-123", VehicleType.CAR);
        check("D-1".equals(driver.getId()), "driver inherits user identity");
        driver.addVehicle(vehicle);
        check(driver.getVehicles().size() == 1, "driver registers a vehicle");
        expectThrows(IllegalArgumentException.class, () -> driver.addVehicle(vehicle));
        driver.removeVehicle(vehicle);
        check(driver.getVehicles().isEmpty(), "driver removes a registered vehicle");
        expectThrows(IllegalArgumentException.class, () -> driver.removeVehicle(vehicle));
    }

    private static void testAdministratorAndIncident() {
        Administrator admin = new Administrator("A-1", "Sam", "sam@example.test", "Manager");
        check("Manager".equals(admin.getRole()), "administrator role is stored");
        ParkingSpace space = new ParkingSpace("S-1", "L1", SpaceType.CAR);
        admin.updateSpace(space, SpaceStatus.OUT_OF_SERVICE);
        check(space.getStatus() == SpaceStatus.OUT_OF_SERVICE, "administrator updates a space");

        Incident incident = new Incident("I-1", "Damage", "Broken sign", space, Instant.now());
        check(incident.getStatus() == IncidentStatus.OPEN, "new incident is open");
        admin.resolveIncident(incident, "Sign replaced");
        check(incident.getStatus() == IncidentStatus.RESOLVED, "administrator resolves incident");
        check("Sign replaced".equals(incident.getResolution()), "incident records resolution note");
        expectThrows(IllegalStateException.class, () -> incident.resolve("Again"));
        expectThrows(IllegalArgumentException.class,
            () -> incident.resolve(" "));
        expectThrows(IllegalArgumentException.class,
            () -> new Incident("I-2", "Damage", "Details", null, Instant.now().plusSeconds(60)));
    }

    private static void testAttendant() {
        ParkingLot lot = new ParkingLot("Main", List.of(
            new ParkingSpace("S-1", "L1", SpaceType.CAR)));
        ParkingService service = new ParkingService(lot, 24);
        Attendant attendant = new Attendant("AT-1", "Lee", "lee@example.test", service);
        ParkingSession session = attendant.recordEntry(Vehicle.create("ABC-123", VehicleType.CAR));
        check(attendant.getAssignedSessions().contains(session), "attendant records entry");
        expectThrows(IllegalStateException.class,
            () -> attendant.recordEntry(Vehicle.create("ABC-123", VehicleType.CAR)));
        attendant.recordExit(session);
        check(attendant.getAssignedSessions().isEmpty(), "attendant records exit");
        expectThrows(IllegalArgumentException.class, () -> attendant.recordExit(session));
    }

    private static void testReservationAndService() {
        Instant arrival = Instant.parse("2026-01-01T00:00:00Z");
        Duration twoHours = Duration.ofHours(2);
        check(new ShortGraceReservationPolicy().calculateExpiry(arrival, twoHours)
                .equals(arrival.plus(Duration.ofMinutes(15))),
            "short grace strategy caps the reservation window at fifteen minutes");
        check(new ExtendedGraceReservationPolicy().calculateExpiry(arrival, twoHours)
                .equals(arrival.plus(Duration.ofHours(4))),
            "extended grace strategy doubles the reservation window");
        check(new OneHourMaximumReservationPolicy().calculateExpiry(arrival, twoHours)
                .equals(arrival.plus(Duration.ofHours(1))),
            "one-hour strategy caps the reservation window");

        Driver driver = new Driver("D-1", "Ari", "ari@example.test");
        Vehicle vehicle = Vehicle.create("ABC-123", VehicleType.CAR);
        driver.addVehicle(vehicle);
        ParkingLot lot = new ParkingLot("Main", List.of(
            new ParkingSpace("S-1", "L1", SpaceType.CAR)));
        ReservationService service = new ReservationService(lot, Duration.ofHours(1),
            new DefaultReservationPolicy());
        Reservation reservation = service.reserve(driver, vehicle);
        check(reservation.getStatus() == ReservationStatus.RESERVED,
            "service creates a reserved reservation");
        check(reservation.getSpace().getStatus() == SpaceStatus.RESERVED,
            "reservation holds its space");
        expectThrows(IllegalArgumentException.class,
            () -> service.reserve(new Driver("D-2", "Bo", "bo@example.test"), vehicle));
        reservation.cancel();
        check(reservation.getStatus() == ReservationStatus.CANCELLED,
            "reservation can be cancelled");
        check(reservation.getSpace().getStatus() == SpaceStatus.AVAILABLE,
            "cancelling releases reserved space");
        expectThrows(IllegalStateException.class, reservation::checkIn);
        expectThrows(IllegalArgumentException.class,
            () -> new ReservationService(lot, Duration.ZERO, new DefaultReservationPolicy()));
    }

    private static void testRate() {
        FeePolicy rate = new Rate();
        Vehicle car = Vehicle.create("RATE-1", VehicleType.CAR);
        check(rate.calculateFee(car, Duration.ZERO).compareTo(BigDecimal.valueOf(50)) == 0,
            "zero duration charges one hour");
        check(rate.calculateFee(car, Duration.ofSeconds(3601)).compareTo(BigDecimal.valueOf(100)) == 0,
            "partial hour rounds up");
        expectThrows(IllegalArgumentException.class,
            () -> rate.calculateFee(car, Duration.ofSeconds(-1)));
    }

    private static void testPaymentAndService() {
        Payment payment = new Payment("P-1", BigDecimal.valueOf(50), PaymentMethod.CASH);
        check(payment.getStatus() == PaymentStatus.PENDING, "new payment is pending");
        payment.recordResult(true, Instant.now());
        check(payment.getStatus() == PaymentStatus.PAID, "successful payment is paid");
        check(payment.getPaidAt() != null, "successful payment records paid time");
        check(payment.receipt().contains("P-1"), "receipt contains payment reference");
        expectThrows(IllegalStateException.class,
            () -> payment.recordResult(true, Instant.now()));
        expectThrows(IllegalArgumentException.class,
            () -> new Payment("P-2", BigDecimal.valueOf(-1), PaymentMethod.CASH));

        ParkingLot lot = new ParkingLot("Main", List.of(
            new ParkingSpace("S-1", "L1", SpaceType.CAR)));
        ParkingService parking = new ParkingService(lot, 24);
        ParkingSession session = parking.startSession(Vehicle.create("XYZ-9", VehicleType.CAR));
        PaymentService payments = new PaymentService("Demo", new Rate(),
            List.of(new CashPaymentProcessor(), new GCashPaymentProcessor()));
        expectThrows(IllegalStateException.class,
            () -> payments.process(session, PaymentMethod.CASH, BigDecimal.valueOf(50)));
        parking.endSession(session);
        Payment declinedPayment = payments.process(session, PaymentMethod.CASH, BigDecimal.valueOf(25));
        check(declinedPayment.getStatus() == PaymentStatus.FAILED,
            "cash processor declines a tender below the amount due");
        expectThrows(IllegalArgumentException.class,
            () -> payments.process(session, PaymentMethod.CASH));
        Payment completedPayment = payments.process(session, PaymentMethod.CASH, BigDecimal.valueOf(50));
        check(completedPayment.getStatus() == PaymentStatus.PAID,
            "payment service pays for completed session");
        check(completedPayment.getCashTendered().compareTo(BigDecimal.valueOf(50)) == 0,
            "cash processor result records the tender");
        expectThrows(IllegalStateException.class,
            () -> payments.process(session, PaymentMethod.CASH, BigDecimal.valueOf(50)));
        check(payments.issueReceipt(completedPayment).contains(completedPayment.getReference()),
            "payment service issues paid receipt");

        ParkingSession walletSession = parking.startSession(Vehicle.create("XYZ-10", VehicleType.CAR));
        parking.endSession(walletSession);
        Payment walletPayment = payments.process(walletSession, PaymentMethod.GCASH);
        check(walletPayment.getStatus() == PaymentStatus.PAID,
            "the same payment service dispatches to the selected wallet processor");
    }

    private static void testEnums() {
        check(VehicleType.values().length == 4, "vehicle types are defined");
        check(SpaceType.values().length == 4, "space types are defined");
        check(PaymentMethod.values().length >= 1, "payment methods are defined");
        check(SpaceStatus.values().length == 4, "space statuses are defined");
        check(SessionStatus.values().length == 2, "session statuses are defined");
        check(PaymentStatus.values().length == 3, "payment statuses are defined");
        check(ReservationStatus.values().length == 5, "reservation statuses are defined");
        check(IncidentStatus.values().length == 2, "incident statuses are defined");
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
        checks++;
    }

    private static void expectThrows(Class<? extends Throwable> expected, Runnable action) {
        try {
            action.run();
        } catch (Throwable actual) {
            if (expected.isInstance(actual)) {
                checks++;
                return;
            }
            throw new AssertionError("Expected " + expected.getSimpleName()
                + " but caught " + actual.getClass().getSimpleName(), actual);
        }
        throw new AssertionError("Expected " + expected.getSimpleName() + " but nothing was thrown");
    }
}
