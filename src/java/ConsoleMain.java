import java.math.BigDecimal;
import java.util.Scanner;

/** Runs one complete parking and payment flow in the console. */
public final class ConsoleMain {
    private ConsoleMain() { }

    public static void main(String[] args) {
        try (Scanner input = new Scanner(System.in)) {
            System.out.println("=== Smart Parking Lot ===");
            System.out.println("1. Park a vehicle and pay");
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
        ConsoleParkingApplication application = new ConsoleParkingApplication();

        System.out.print("Enter vehicle plate: ");
        String plate = input.nextLine();
        VehicleType vehicleType = chooseVehicleType(input);

        ParkingSession session = application.parkAndCompleteSession(plate, vehicleType);
        System.out.println("Vehicle parked in space " + session.getSpace().getId() + ".");
        System.out.println("Parking session completed.");

        PaymentMethod method = choosePaymentMethod(input);
        Payment payment = application.processPayment(session, method, amountDue -> {
            System.out.println("Amount due: PHP " + amountDue);
            System.out.print("Enter cash amount: PHP ");
            return readAmount(input);
        });
        System.out.println(application.describePaymentResult(payment));
    }

    private static VehicleType chooseVehicleType(Scanner input) {
        VehicleType[] types = VehicleType.values();
        System.out.println("Choose vehicle type:");
        for (int index = 0; index < types.length; index++) {
            System.out.println((index + 1) + ". " + types[index]);
        }
        return types[readChoice(input, types.length) - 1];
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
                if (choice >= 1 && choice <= numberOfOptions) {
                    return choice;
                }
            } catch (NumberFormatException ignored) {
                // Ask again when the console input is not a menu number.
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
                // Ask again when the amount is not a valid number.
            }
            System.out.print("Enter a valid non-negative amount: PHP ");
        }
    }
}
