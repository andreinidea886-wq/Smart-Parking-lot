import java.math.BigDecimal;
import java.util.List;
import java.util.Scanner;

/** Console input/output adapter for the integrated parking application. */
public final class ConsoleMain {
    private ConsoleMain() { }

    public static void main(String[] args) {
        ConsoleParkingApplication application = new ConsoleParkingApplication();
        try (Scanner input = new Scanner(System.in)) {
            System.out.println("=== Smart Parking Lot ===");
            System.out.println(application.getPersistenceMessage());
            while (true) {
                System.out.println("1. Run the integrated park, queue, and pay flow");
                System.out.println("2. Open staff view");
                System.out.println("0. Exit");
                System.out.print("Choose an option: ");
                String choice = input.nextLine().trim();
                if (choice.equals("1")) {
                    try {
                        runParkingFlow(input, application);
                    } catch (IllegalArgumentException | IllegalStateException exception) {
                        System.out.println("Unable to complete parking flow: " + exception.getMessage());
                        System.out.println("Returning to the main menu.");
                    }
                } else if (choice.equals("2")) {
                    runStaffView(input, application);
                } else if (choice.equals("0")) {
                    System.out.println("Goodbye.");
                    return;
                } else {
                    System.out.println("Please choose 1, 2, or 0.");
                }
            }
        }
    }

    private static void runParkingFlow(Scanner input, ConsoleParkingApplication application) {
        System.out.print("Enter driver name: ");
        String driverName = input.nextLine();
        System.out.print("Enter driver contact: ");
        String driverContact = input.nextLine();
        System.out.print("Enter vehicle plate: ");
        String plate = input.nextLine();
        VehicleType vehicleType = chooseVehicleType(input);
        ReservationPolicy policy = chooseReservationPolicy(input);

        System.out.println("Enter a second driver's details to demonstrate FIFO queueing.");
        System.out.print("Next driver name: ");
        String waitingDriverName = input.nextLine();
        System.out.print("Next driver contact: ");
        String waitingDriverContact = input.nextLine();
        System.out.print("Next vehicle plate: ");
        String waitingPlate = input.nextLine();

        PaymentMethod method = choosePaymentMethod(input);
        List<String> results = application.runMainFlow(driverName, driverContact, plate,
            waitingDriverName, waitingDriverContact, waitingPlate, vehicleType, policy, method,
            amountDue -> {
                System.out.println("Amount due: PHP " + amountDue
                    + ". If a previous tender was insufficient, enter a higher amount.");
                System.out.print("Enter cash amount: PHP ");
                return readAmount(input);
            });
        results.forEach(System.out::println);
    }

    private static void runStaffView(Scanner input, ConsoleParkingApplication application) {
        while (true) {
            System.out.println();
            application.getStaffStatusReport().forEach(System.out::println);
            System.out.println("Staff actions:");
            System.out.println("1. Refresh status");
            System.out.println("2. Change a space status");
            System.out.println("3. Resolve an incident");
            System.out.println("4. Report an incident");
            System.out.println("0. Return to main menu");
            System.out.print("Choose an action: ");
            String choice = input.nextLine().trim();
            if (choice.equals("0")) return;
            if (choice.equals("1")) continue;
            if (choice.equals("2")) {
                updateSpaceStatus(input, application);
            } else if (choice.equals("3")) {
                resolveIncident(input, application);
            } else if (choice.equals("4")) {
                reportIncident(input, application);
            } else {
                System.out.println("Please choose 1, 2, 3, 4, or 0.");
            }
        }
    }

    private static void updateSpaceStatus(Scanner input, ConsoleParkingApplication application) {
        System.out.print("Enter the parking space ID: ");
        String spaceId = input.nextLine();
        System.out.println("1. Available");
        System.out.println("2. Out of service");
        SpaceStatus status = readChoice(input, 2) == 1 ? SpaceStatus.AVAILABLE : SpaceStatus.OUT_OF_SERVICE;
        try {
            application.updateSpaceStatus(spaceId, status);
            System.out.println("Space status updated through the application.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            System.out.println("Unable to update space: " + exception.getMessage());
        }
    }

    private static void resolveIncident(Scanner input, ConsoleParkingApplication application) {
        System.out.print("Enter incident ID: ");
        String incidentId = input.nextLine();
        System.out.print("Enter resolution note: ");
        String note = input.nextLine();
        try {
            application.resolveIncident(incidentId, note);
            System.out.println("Incident resolved through the application.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            System.out.println("Unable to resolve incident: " + exception.getMessage());
        }
    }

    private static void reportIncident(Scanner input, ConsoleParkingApplication application) {
        System.out.print("Enter incident details: ");
        String details = input.nextLine();
        System.out.print("Enter a related space ID, or press Enter for none: ");
        String spaceId = input.nextLine();
        try {
            Incident incident = application.reportIncident(details, spaceId);
            System.out.println("Incident " + incident.getId() + " recorded through the application.");
        } catch (IllegalArgumentException exception) {
            System.out.println("Unable to report incident: " + exception.getMessage());
        }
    }

    private static VehicleType chooseVehicleType(Scanner input) {
        VehicleType[] types = VehicleType.values();
        System.out.println("Choose vehicle type:");
        for (int index = 0; index < types.length; index++) {
            System.out.println((index + 1) + ". " + types[index]);
        }
        return types[readChoice(input, types.length) - 1];
    }

    private static ReservationPolicy chooseReservationPolicy(Scanner input) {
        System.out.println("Choose reservation rule:");
        System.out.println("1. Default window");
        System.out.println("2. Short grace (maximum 15 minutes)");
        System.out.println("3. Extended grace (double window)");
        System.out.println("4. One-hour maximum window");
        int choice = readChoice(input, 4);
        switch (choice) {
            case 1: return new DefaultReservationPolicy();
            case 2: return new ShortGraceReservationPolicy();
            case 3: return new ExtendedGraceReservationPolicy();
            case 4: return new OneHourMaximumReservationPolicy();
            default: throw new IllegalStateException("Unexpected reservation policy choice");
        }
    }

    private static PaymentMethod choosePaymentMethod(Scanner input) {
        PaymentMethod[] methods = PaymentMethod.values();
        System.out.println("Choose payment method:");
        for (int index = 0; index < methods.length; index++) {
            System.out.println((index + 1) + ". " + methods[index]);
        }
        return methods[readChoice(input, methods.length) - 1];
    }

    private static int readChoice(Scanner input, int numberOfOptions) {
        while (true) {
            System.out.print("Enter a number (1-" + numberOfOptions + "): ");
            try {
                return parseChoice(input.nextLine(), numberOfOptions);
            } catch (IllegalArgumentException exception) {
                System.out.println(exception.getMessage());
            }
        }
    }

    private static int parseChoice(String value, int numberOfOptions) {
        final int choice;
        try {
            choice = Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Menu choice must be a whole number.", exception);
        }
        if (choice < 1 || choice > numberOfOptions) {
            throw new IllegalArgumentException("Choose a number from 1 to " + numberOfOptions + ".");
        }
        return choice;
    }

    private static BigDecimal readAmount(Scanner input) {
        while (true) {
            try {
                return parseAmount(input.nextLine());
            } catch (IllegalArgumentException exception) {
                System.out.print(exception.getMessage() + " Enter a valid non-negative amount: PHP ");
            }
        }
    }

    private static BigDecimal parseAmount(String value) {
        final BigDecimal amount;
        try {
            amount = new BigDecimal(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Cash amount must be a number.", exception);
        }
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("Cash amount cannot be negative.");
        }
        return amount;
    }
}
