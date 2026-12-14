import java.math.BigDecimal;
import java.util.List;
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
        ParkingLot lot = createDemoParkingLot();
        ParkingService parkingService = new ParkingService(lot, 24);
        PaymentService paymentService = new PaymentService("Console demo", new Rate(), List.of(
            new MayaPaymentProcessor(),
            new PayPalPaymentProcessor(),
            new GCashPaymentProcessor(),
            new GoMoPaymentProcessor(),
            new CashPaymentProcessor(),
            new OtherEWalletPaymentProcessor()
        ));

        System.out.print("Enter vehicle plate: ");
        Vehicle vehicle = Vehicle.create(input.nextLine(), chooseVehicleType(input));

        ParkingSession session = parkingService.startSession(vehicle);
        System.out.println("Vehicle parked in space " + session.getSpace().getId() + ".");

        parkingService.endSession(session);
        System.out.println("Parking session completed.");

        PaymentMethod method = choosePaymentMethod(input);
        Payment payment;
        if (method == PaymentMethod.CASH) {
            System.out.println("Amount due: PHP " + paymentService.getAmountDue(session));
            System.out.print("Enter cash amount: PHP ");
            payment = paymentService.process(session, method, readAmount(input));
        } else {
            payment = paymentService.process(session, method);
        }
        if (payment.getStatus() == PaymentStatus.PAID) {
            System.out.println("Payment complete: " + paymentService.issueReceipt(payment));
        } else {
            System.out.println("Payment was declined. The completed session can be paid again.");
        }
    }

    private static ParkingLot createDemoParkingLot() {
        return new ParkingLot("Console Demo Lot", List.of(
            new ParkingSpace("C-01", "Level 1", SpaceType.CAR),
            new ParkingSpace("M-01", "Level 1", SpaceType.MOTORCYCLE),
            new ParkingSpace("SV-01", "Level 1", SpaceType.SUV_VAN),
            new ParkingSpace("TB-01", "Level 1", SpaceType.TRUCK_BUS)
        ));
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
