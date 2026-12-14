import java.math.BigDecimal;
import java.util.List;
import java.util.Scanner;

/** Console input/output adapter for the integrated parking application. */
public final class ConsoleMain {
    private ConsoleMain() { }

    public static void main(String[] args) {
        try (Scanner input = new Scanner(System.in)) {
            System.out.println("=== Smart Parking Lot ===");
            System.out.println("1. Run the integrated park, queue, and pay flow");
            System.out.println("0. Exit");
            System.out.print("Choose an option: ");

            if (input.nextLine().trim().equals("1")) {
                runParkingFlow(input);
            } else {
                System.out.println("Goodbye.");
            }
        }
    }

    private static void runParkingFlow(Scanner input) {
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
        ConsoleParkingApplication application = new ConsoleParkingApplication();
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
                int choice = Integer.parseInt(input.nextLine().trim());
                if (choice >= 1 && choice <= numberOfOptions) return choice;
            } catch (NumberFormatException ignored) {
                // Keep prompting when input is not a menu number.
            }
            System.out.println("Please enter one of the listed numbers.");
        }
    }

    private static BigDecimal readAmount(Scanner input) {
        while (true) {
            try {
                BigDecimal amount = new BigDecimal(input.nextLine().trim());
                if (amount.signum() >= 0) return amount;
            } catch (NumberFormatException ignored) {
                // Keep prompting when input is not a valid amount.
            }
            System.out.print("Enter a valid non-negative amount: PHP ");
        }
    }
}
