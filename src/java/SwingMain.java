import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/** Swing input/output adapter for the shared parking application. */
public final class SwingMain extends JFrame {
    private static final String[] POLICY_NAMES = {
        "Default window", "Short grace", "Extended grace", "One-hour maximum"
    };

    private final ConsoleParkingApplication application;
    private final JTextField driverName = new JTextField(20);
    private final JTextField driverContact = new JTextField(20);
    private final JTextField plate = new JTextField(20);
    private final JTextField waitingDriverName = new JTextField(20);
    private final JTextField waitingDriverContact = new JTextField(20);
    private final JTextField waitingPlate = new JTextField(20);
    private final JComboBox<VehicleType> vehicleType = new JComboBox<>(VehicleType.values());
    private final JComboBox<String> policy = new JComboBox<>(POLICY_NAMES);
    private final JComboBox<PaymentMethod> paymentMethod = new JComboBox<>(PaymentMethod.values());
    private final DefaultTableModel staffTableModel = new DefaultTableModel(
        new Object[] {"Record", "Details"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

    private SwingMain() {
        super("Smart Parking Lot — Swing Demo");
        application = new ConsoleParkingApplication();
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(850, 650);
        setLocationRelativeTo(null);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Parking flow", createFlowPanel());
        tabs.addTab("Staff status", createStaffPanel());
        add(tabs, BorderLayout.CENTER);

        refreshStaffStatus();
        JOptionPane.showMessageDialog(this, application.getPersistenceMessage(),
            "Parking data", JOptionPane.INFORMATION_MESSAGE);
    }

    private JPanel createFlowPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel form = new JPanel(new GridBagLayout());
        int row = 0;
        row = addHeading(form, "First driver", row);
        row = addField(form, "Name", driverName, row);
        row = addField(form, "Contact", driverContact, row);
        row = addField(form, "Vehicle plate", plate, row);
        row = addHeading(form, "Second driver (FIFO queue demonstration)", row);
        row = addField(form, "Name", waitingDriverName, row);
        row = addField(form, "Contact", waitingDriverContact, row);
        row = addField(form, "Vehicle plate", waitingPlate, row);
        row = addField(form, "Vehicle type", vehicleType, row);
        row = addField(form, "Reservation rule", policy, row);
        addField(form, "Payment method", paymentMethod, row);

        JButton runButton = new JButton("Run parking flow");
        runButton.addActionListener(event -> runParkingFlow());
        JPanel actions = new JPanel();
        actions.add(runButton);
        panel.add(new JScrollPane(form), BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel createStaffPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JTable table = new JTable(staffTableModel);
        table.setFillsViewportHeight(true);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        JButton refreshButton = new JButton("Refresh status");
        refreshButton.addActionListener(event -> refreshStaffStatus());
        JPanel actions = new JPanel();
        actions.add(refreshButton);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private int addHeading(JPanel panel, String text, int row) {
        GridBagConstraints constraints = constraints(0, row);
        constraints.gridwidth = 2;
        JLabel heading = new JLabel(text);
        heading.setBorder(BorderFactory.createEmptyBorder(10, 0, 3, 0));
        panel.add(heading, constraints);
        return row + 1;
    }

    private int addField(JPanel panel, String label, java.awt.Component input, int row) {
        panel.add(new JLabel(label + ":"), constraints(0, row));
        GridBagConstraints inputConstraints = constraints(1, row);
        inputConstraints.fill = GridBagConstraints.HORIZONTAL;
        inputConstraints.weightx = 1;
        panel.add(input, inputConstraints);
        return row + 1;
    }

    private GridBagConstraints constraints(int column, int row) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = column;
        constraints.gridy = row;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.insets = new Insets(4, 6, 4, 6);
        return constraints;
    }

    private void runParkingFlow() {
        try {
            List<String> results = application.runMainFlow(
                driverName.getText(), driverContact.getText(), plate.getText(),
                waitingDriverName.getText(), waitingDriverContact.getText(), waitingPlate.getText(),
                (VehicleType) vehicleType.getSelectedItem(), createSelectedPolicy(),
                (PaymentMethod) paymentMethod.getSelectedItem(), this::askForCashTender);
            refreshStaffStatus();
            JOptionPane.showMessageDialog(this, String.join("\n", results),
                "Parking flow complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            refreshStaffStatus();
            showError("Unable to complete parking flow", exception);
        }
    }

    private ReservationPolicy createSelectedPolicy() {
        switch (policy.getSelectedIndex()) {
            case 0: return new DefaultReservationPolicy();
            case 1: return new ShortGraceReservationPolicy();
            case 2: return new ExtendedGraceReservationPolicy();
            case 3: return new OneHourMaximumReservationPolicy();
            default: throw new IllegalStateException("Choose a reservation rule.");
        }
    }

    private BigDecimal askForCashTender(BigDecimal amountDue) {
        String entered = JOptionPane.showInputDialog(this,
            "Amount due: PHP " + amountDue + "\nEnter the cash amount tendered:",
            "Cash payment", JOptionPane.QUESTION_MESSAGE);
        if (entered == null) throw new IllegalStateException("Cash payment was cancelled.");
        try {
            return new BigDecimal(entered.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Enter a valid number for the cash amount.", exception);
        }
    }

    private void refreshStaffStatus() {
        staffTableModel.setRowCount(0);
        String section = "Status";
        for (String line : application.getStaffStatusReport()) {
            String value = line.trim();
            if (value.endsWith(":")) {
                section = value.substring(0, value.length() - 1);
            } else if (value.startsWith("Staff status")) {
                staffTableModel.addRow(new Object[] {"Lot", value.substring("Staff status".length()).trim()});
            } else if (!value.isEmpty()) {
                int separator = value.indexOf(':');
                if (value.startsWith("Capacity:")) {
                    staffTableModel.addRow(new Object[] {"Capacity", value.substring(separator + 1).trim()});
                } else {
                    staffTableModel.addRow(new Object[] {section, value});
                }
            }
        }
    }

    private void showError(String title, Exception exception) {
        JOptionPane.showMessageDialog(this, exception.getMessage(), title, JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new SwingMain().setVisible(true));
    }
}
