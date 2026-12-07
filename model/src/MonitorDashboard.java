
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.util.List;

/**
 * Displays the drone monitoring dashboard.
 * This class presents drone telemetry, the drone grid,
 * and the anomaly log to the operator.
 */
public class MonitorDashboard {

    private final MonitorController myController;

    private final JFrame myFrame;
    private final JPanel myDroneGrid;
    private final DefaultTableModel myTelemetryModel;
    private final DefaultTableModel myAnomalyModel;
    private final JTextArea myDetailsArea;

    public MonitorDashboard(final MonitorController theController) {

        if (theController == null) {
            throw new IllegalArgumentException("Controller cannot be null.");
        }

        myController = theController;

        myFrame = new JFrame("Autonomous Drone Security Monitor");

        myDroneGrid = new JPanel(new GridLayout(0, 3, 10, 10));

        myTelemetryModel = new DefaultTableModel(
                new Object[]{
                        "Drone ID",
                        "Latitude",
                        "Longitude",
                        "Altitude",
                        "Battery",
                        "Orientation",
                        "Velocity"
                }, 0) {

            @Override
            public boolean isCellEditable(final int theRow, final int theColumn) {
                return false;
            }
        };

        myAnomalyModel = new DefaultTableModel(
                new Object[]{
                        "Drone ID",
                        "Timestamp",
                        "Anomaly Type",
                        "Details"
                }, 0) {

            @Override
            public boolean isCellEditable(final int theRow, final int theColumn) {
                return false;
            }
        };

        myDetailsArea = new JTextArea(5, 30);
        myDetailsArea.setEditable(false);
        myDetailsArea.setLineWrap(true);
        myDetailsArea.setWrapStyleWord(true);

        // Build the interface on Swing's event dispatch thread.
        SwingUtilities.invokeLater(this::initializeDashboard);
    }

    /**
     * Creates and displays the main dashboard window.
     */
    private void initializeDashboard() {

        myFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        myFrame.setSize(1000, 700);
        myFrame.setLocationRelativeTo(null);
        myFrame.setMinimumSize(new Dimension(800, 600));

        buildMenu();

        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Display the simulated drone fleet in an abstract grid.
        JPanel gridPanel = new JPanel(new BorderLayout());
        gridPanel.setBorder(BorderFactory.createTitledBorder("Drone Grid"));
        gridPanel.add(new JScrollPane(myDroneGrid), BorderLayout.CENTER);

        // Display the current telemetry values for every drone.
        JPanel telemetryPanel = new JPanel(new BorderLayout());
        telemetryPanel.setBorder(
                BorderFactory.createTitledBorder("Live Drone Telemetry"));

        JTable telemetryTable = new JTable(myTelemetryModel);
        telemetryPanel.add(new JScrollPane(telemetryTable), BorderLayout.CENTER);

        // Display the anomaly log and the selected alert's details.
        JPanel anomalyPanel = new JPanel(new BorderLayout(5, 5));
        anomalyPanel.setBorder(
                BorderFactory.createTitledBorder("Anomaly Log"));

        JTable anomalyTable = new JTable(myAnomalyModel);
        anomalyTable.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION);

        anomalyTable.getSelectionModel().addListSelectionListener(theEvent -> {

            if (!theEvent.getValueIsAdjusting()) {
                displaySelectedAnomaly(anomalyTable);
            }
        });

        JScrollPane anomalyScrollPane = new JScrollPane(anomalyTable);
        anomalyPanel.add(anomalyScrollPane, BorderLayout.CENTER);

        JPanel detailsPanel = new JPanel(new BorderLayout());
        detailsPanel.setBorder(
                BorderFactory.createTitledBorder("Anomaly Details"));
        detailsPanel.add(new JScrollPane(myDetailsArea), BorderLayout.CENTER);

        anomalyPanel.add(detailsPanel, BorderLayout.SOUTH);

        // Arrange the drone grid, telemetry, and anomaly log on one screen.
        JSplitPane upperPanel = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                gridPanel,
                telemetryPanel
        );
        upperPanel.setResizeWeight(0.45);

        JSplitPane mainSplitPane = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                upperPanel,
                anomalyPanel
        );
        mainSplitPane.setResizeWeight(0.55);

        mainPanel.add(mainSplitPane, BorderLayout.CENTER);

        myFrame.setContentPane(mainPanel);
        myFrame.setVisible(true);
    }

    /**
     * Builds the File and Help menus required by the SRS.
     */
    public void buildMenu() {

        JMenuBar menuBar = new JMenuBar();

        // File menu contains the export and exit actions.
        JMenu fileMenu = new JMenu("File");

        JMenuItem csvExport = new JMenuItem("Save Anomaly Log to CSV");

        csvExport.addActionListener(theEvent -> exportAnomalyLog());

        JMenuItem exit = new JMenuItem("Exit");

        exit.addActionListener(theEvent -> {

            myController.shutdown();
            myFrame.dispose();
        });

        fileMenu.add(csvExport);
        fileMenu.addSeparator();
        fileMenu.add(exit);

        // Help menu contains the application information and instructions.
        JMenu helpMenu = new JMenu("Help");

        JMenuItem about = new JMenuItem("About");

        about.addActionListener(theEvent -> showAbout());

        JMenuItem instructions = new JMenuItem("Instructions");

        instructions.addActionListener(theEvent -> showInstructions());

        helpMenu.add(about);
        helpMenu.add(instructions);

        menuBar.add(fileMenu);
        menuBar.add(helpMenu);

        myFrame.setJMenuBar(menuBar);
    }

    /**
     * Opens a file chooser and exports the stored anomaly records.
     */
    private void exportAnomalyLog() {

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Save Anomaly Log");

        fileChooser.setSelectedFile(new File("anomaly-log.csv"));

        int result = fileChooser.showSaveDialog(myFrame);

        if (result == JFileChooser.APPROVE_OPTION) {

            try {
                myController.exportAnomalyLog(
                        fileChooser.getSelectedFile().toPath()
                );

                JOptionPane.showMessageDialog(
                        myFrame,
                        "Anomaly log exported successfully!",
                        "Export Complete",
                        JOptionPane.INFORMATION_MESSAGE
                );

            } catch (Exception theException) {

                JOptionPane.showMessageDialog(
                        myFrame,
                        "Could not export anomaly log: "
                                + theException.getMessage(),
                        "Export Error",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }

    /**
     * Displays the application name, version, and authors.
     */
    private void showAbout() {

        JOptionPane.showMessageDialog(
                myFrame,
                "Autonomous Drone Security Monitor\n"
                        + "Version 1.0\n"
                        + "Authors: Project Team",
                "About",
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    /**
     * Displays instructions for using the monitoring application.
     */
    private void showInstructions() {

        String instructions =
                "AUTONOMOUS DRONE SECURITY MONITOR - INSTRUCTIONS\n\n"
                        + "Drone Grid:\n"
                        + "Displays the drones participating in the simulation.\n\n"
                        + "Live Drone Telemetry:\n"
                        + "Displays each drone's latitude, longitude, altitude, "
                        + "battery, orientation, and velocity.\n\n"
                        + "Anomaly Log:\n"
                        + "Displays detected anomalies as they occur.\n\n"
                        + "Anomaly Details:\n"
                        + "Select an anomaly in the log to view its details.\n\n"
                        + "CSV Export:\n"
                        + "Select File > Save Anomaly Log to CSV to export "
                        + "stored anomaly records.";

        JTextArea instructionsArea = new JTextArea(instructions);
        instructionsArea.setEditable(false);
        instructionsArea.setLineWrap(true);
        instructionsArea.setWrapStyleWord(true);
        instructionsArea.setCaretPosition(0);

        JScrollPane scrollPane = new JScrollPane(instructionsArea);
        scrollPane.setPreferredSize(new Dimension(450, 300));

        JOptionPane.showMessageDialog(
                myFrame,
                scrollPane,
                "Instructions",
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    /**
     * Updates the dashboard with the latest drone telemetry.
     *
     * @param theDrones drones whose telemetry should be displayed
     */
    public void updateDrones(final List<Drone> theDrones) {

        if (theDrones == null) {
            throw new IllegalArgumentException("Drone list cannot be null.");
        }

        SwingUtilities.invokeLater(() -> {

            myDroneGrid.removeAll();
            myTelemetryModel.setRowCount(0);

            for (Drone drone : theDrones) {

                if (drone == null) {
                    continue;
                }

                String droneID = drone.getDroneID();

                // Display each drone in the abstract grid.
                JPanel dronePanel = new JPanel(new BorderLayout());
                dronePanel.setBorder(
                        BorderFactory.createLineBorder(Color.GRAY));

                JLabel droneLabel = new JLabel(
                        droneID,
                        SwingConstants.CENTER
                );

                droneLabel.setFont(
                        new Font("Arial", Font.BOLD, 16));

                dronePanel.add(droneLabel, BorderLayout.CENTER);
                myDroneGrid.add(dronePanel);

                // Add the drone's current telemetry to the table.
                myTelemetryModel.addRow(new Object[]{
                        droneID,
                        drone.getLatitude(),
                        drone.getLongitude(),
                        drone.getAltitude(),
                        drone.getBattery(),
                        drone.getOrientation(),
                        drone.getVelocity()
                });
            }

            myDroneGrid.revalidate();
            myDroneGrid.repaint();
        });
    }

    /**
     * Adds a detected anomaly to the dashboard's current-session log.
     *
     * @param theDroneID affected drone's ID
     * @param theTimestamp time the anomaly was detected
     * @param theType anomaly classification
     * @param theDetails description of the anomaly
     */
    public void addAnomaly(
            final String theDroneID,
            final String theTimestamp,
            final String theType,
            final String theDetails) {

        if (theDroneID == null || theTimestamp == null
                || theType == null || theDetails == null) {
            throw new IllegalArgumentException(
                    "Anomaly information cannot contain null values.");
        }

        SwingUtilities.invokeLater(() -> {

            myAnomalyModel.addRow(new Object[]{
                    theDroneID,
                    theTimestamp,
                    theType,
                    theDetails
            });

            // Visually distinguish anomaly types in the log.
            // The anomaly type remains visible as text for clarity.
        });
    }

    /**
     * Displays the details of the selected anomaly log entry.
     *
     * @param theAnomalyTable anomaly table containing the selected entry
     */
    private void displaySelectedAnomaly(final JTable theAnomalyTable) {

        int selectedRow = theAnomalyTable.getSelectedRow();

        if (selectedRow < 0) {
            myDetailsArea.setText("");
            return;
        }

        String droneID = String.valueOf(
                myAnomalyModel.getValueAt(selectedRow, 0));

        String timestamp = String.valueOf(
                myAnomalyModel.getValueAt(selectedRow, 1));

        String type = String.valueOf(
                myAnomalyModel.getValueAt(selectedRow, 2));

        String details = String.valueOf(
                myAnomalyModel.getValueAt(selectedRow, 3));

        myDetailsArea.setText(
                "Drone ID: " + droneID + "\n"
                        + "Timestamp: " + timestamp + "\n"
                        + "Anomaly Type: " + type + "\n"
                        + "Details: " + details
        );
    }
}
