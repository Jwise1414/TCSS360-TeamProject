import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.io.File;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The main window: shows the header, status line and the menus.
 */
public class MonitorDashboard {
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter CLOCK_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final int MS_PER_SECOND = 1000;

    private static final Color BACKGROUND = new Color(0x1E2228);
    private static final Color TEXT = new Color(0xE6E8EB);
    private static final Color MUTED = new Color(0x9AA3AD);
    private static final Color LOG_BACKGROUND = new Color(0x15181C);
    private static final int LOG_MARGIN = 10;
    private static final String NO_ANOMALIES = "No anomalies recorded.";
    private static final String NO_MATCHES = "No anomalies match this filter.";
    private static final String NO_ERRORS = "No active errors.";
    private static final String ALL_FILTER_NAME = "All anomalies";

    private static final String FONT_NAME = "Segoe UI";
    private static final int TITLE_FONT_SIZE = 26;
    private static final int SUBTITLE_FONT_SIZE = 14;
    private static final int STATUS_FONT_SIZE = 13;
    private static final int LOG_FONT_SIZE = 12;

    private static final int FRAME_WIDTH = 1200;
    private static final int FRAME_HEIGHT = 700;
    private static final double MAP_SHARE = 0.55;
    private static final int SPLIT_DIVIDER = 8;
    private static final int PADDING_TOP = 24;
    private static final int PADDING_SIDE = 28;
    private static final int PADDING_BOTTOM = 20;
    private static final int DIALOG_LOG_WIDTH = 450;
    private static final int DIALOG_LOG_HEIGHT = 250;

    private static final String FRAME_TITLE = "Monitor Dashboard";
    private static final String UPDATE_TITLE = "Update";
    private static final String ERRORS_TITLE = "Active Errors";
    private static final String FILTER_ID_TITLE = "Filter by ID";
    private static final String SEARCH_TYPE_TITLE = "Search By Type";
    private static final String START_SIMULATION = "Start Simulation";
    private static final String STOP_SIMULATION = "Stop Simulation";
    private static final String COLUMN_GAP = "  ";
    private static final String EXPORT_TITLE = "Save Anomaly Log";
    private static final String CSV_EXTENSION = "csv";
    private static final String DEFAULT_CSV_NAME = "anomaly-log.csv";
    private static final String FORCE_TITLE = "Force Anomaly";

    private final JFrame myFrame = new JFrame(FRAME_TITLE);
    private final JPanel myPanel = new JPanel();
    private final JLabel myStatusLabel = new JLabel("Starting simulation...");
    private final JTextArea myLogArea = new JTextArea();
    private final JLabel myFilterLabel = new JLabel();
    private final DroneMapPanel myMap = new DroneMapPanel();
    private final TelemetryTablePanel myTelemetryTable = new TelemetryTablePanel();
    private final AudioAlert myAudioAlert = new AudioAlert();
    private final Timer mySimulationTimer =
            new Timer(TelemetryGenerator.UPDATE_INTERVAL, e -> simulationTick());
    private final JMenuItem mySimulationItem = new JMenuItem(START_SIMULATION);
    private Predicate<AnomalyRecord> myFilter = r -> true;
    private String myFilterName = ALL_FILTER_NAME;
    private boolean myShowingErrors;
    private MonitorController myController;

    MonitorDashboard() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (final ClassNotFoundException | InstantiationException
                       | IllegalAccessException | UnsupportedLookAndFeelException e) {
            // fall back to the default Swing look and feel
            System.err.println("Could not load system look and feel: " + e.getMessage());
        }
        //GUI
        myFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        myFrame.setSize(FRAME_WIDTH, FRAME_HEIGHT);
        myFrame.setLocationRelativeTo(null);
        myFrame.setResizable(true);

        myPanel.setLayout(new BorderLayout());
        myPanel.setBackground(BACKGROUND);
        myPanel.setBorder(BorderFactory.createEmptyBorder(PADDING_TOP, PADDING_SIDE,
                PADDING_BOTTOM, PADDING_SIDE));

        final JLabel title = new JLabel("Drone Monitor");
        title.setFont(new Font(FONT_NAME, Font.BOLD, TITLE_FONT_SIZE));
        title.setForeground(TEXT);
        final JLabel subtitle = new JLabel("Telemetry and anomaly alerts");
        subtitle.setFont(new Font(FONT_NAME, Font.PLAIN, SUBTITLE_FONT_SIZE));
        subtitle.setForeground(MUTED);

        final JPanel header = new JPanel(new GridLayout(2, 1));
        header.setOpaque(false);
        header.add(title);
        header.add(subtitle);
        myPanel.add(header, BorderLayout.NORTH);

        // log Area
        myLogArea.setEditable(false);
        myLogArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, LOG_FONT_SIZE));
        myLogArea.setBackground(LOG_BACKGROUND);
        myLogArea.setForeground(TEXT);
        myLogArea.setText(NO_ANOMALIES);
        final JScrollPane logScroll = new JScrollPane(myLogArea);
        logScroll.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(LOG_MARGIN, 0, LOG_MARGIN, 0),
                BorderFactory.createLineBorder(MUTED)));
        logScroll.setOpaque(false);
        logScroll.getViewport().setBackground(LOG_BACKGROUND);

        myFilterLabel.setFont(new Font(FONT_NAME, Font.BOLD, STATUS_FONT_SIZE));
        myFilterLabel.setForeground(TEXT);
        myFilterLabel.setBorder(BorderFactory.createEmptyBorder(LOG_MARGIN, 0, 0, 0));
        myFilterLabel.setText("Showing: " + ALL_FILTER_NAME + " (0)");

        final JPanel logPanel = new JPanel(new BorderLayout());
        logPanel.setOpaque(false);
        logPanel.add(myFilterLabel, BorderLayout.NORTH);
        logPanel.add(logScroll, BorderLayout.CENTER);

        // live map on the left, anomaly log on the right
        final JLabel mapLabel = new JLabel("Live Map");
        mapLabel.setFont(new Font(FONT_NAME, Font.BOLD, STATUS_FONT_SIZE));
        mapLabel.setForeground(TEXT);
        mapLabel.setBorder(BorderFactory.createEmptyBorder(LOG_MARGIN, 0, 0, 0));
        myMap.setBorder(BorderFactory.createLineBorder(MUTED));
        final JPanel mapHolder = new JPanel(new BorderLayout());
        mapHolder.setOpaque(false);
        mapHolder.setBorder(BorderFactory.createEmptyBorder(LOG_MARGIN, 0, LOG_MARGIN, 0));
        mapHolder.add(myMap, BorderLayout.CENTER);
        final JPanel mapPanel = new JPanel(new BorderLayout());
        mapPanel.setOpaque(false);
        mapPanel.add(mapLabel, BorderLayout.NORTH);
        mapPanel.add(mapHolder, BorderLayout.CENTER);

        // live telemetry table under the map, one row per drone
        final JLabel telemetryLabel = new JLabel("Live Telemetry");
        telemetryLabel.setFont(new Font(FONT_NAME, Font.BOLD, STATUS_FONT_SIZE));
        telemetryLabel.setForeground(TEXT);
        telemetryLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, LOG_MARGIN / 2, 0));
        final JPanel telemetryPanel = new JPanel(new BorderLayout());
        telemetryPanel.setOpaque(false);
        telemetryPanel.add(telemetryLabel, BorderLayout.NORTH);
        telemetryPanel.add(myTelemetryTable, BorderLayout.CENTER);
        mapPanel.add(telemetryPanel, BorderLayout.SOUTH);

        final JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, mapPanel, logPanel);
        split.setResizeWeight(MAP_SHARE);
        split.setDividerSize(SPLIT_DIVIDER);
        split.setBorder(null);
        split.setOpaque(false);
        myPanel.add(split, BorderLayout.CENTER);

        myStatusLabel.setFont(new Font(FONT_NAME, Font.PLAIN, STATUS_FONT_SIZE));
        myStatusLabel.setForeground(MUTED);
        myPanel.add(myStatusLabel, BorderLayout.SOUTH);

        myFrame.add(myPanel);
        buildMenu();
        myFrame.setVisible(true);
    }


    /**
     * Replaces the drones with the simulated fleet and starts moving them
     * every TelemetryGenerator.UPDATE_INTERVAL, checking for anomalies after
     * each move.
     *
     * @throws IllegalStateException if no controller has been set
     */
    public void startSimulation() {
        if (myController == null) {
            throw new IllegalStateException("Set a controller before starting the simulation.");
        }
        myController.startSimulation();
        mySimulationTimer.start();
        syncSimulationControls();
        simulationTick();
    }

    private void stopSimulation() {
        myController.stopSimulation();
        syncSimulationControls();
        myStatusLabel.setText("Simulation stopped. Choose Start Simulation from the Menu to "
                + "start a new fleet.");
    }

    // Moves the simulated drones one step, then checks them for anomalies.
    private void simulationTick() {
        if (myController == null || !myController.isSimulationRunning()) {
            syncSimulationControls();
            return;
        }
        myController.stepSimulation();
        try {
            runUpdate();
        } catch (final IllegalStateException ex) {
            // database problem: report it quietly and try again on the next tick
            myStatusLabel.setText("Database error at " + CLOCK_FORMAT.format(Instant.now())
                    + ": " + ex.getMessage());
        }
    }

    // Keeps the timer and the Start/Stop menu item in step with the controller.
    private void syncSimulationControls() {
        final boolean running = myController != null && myController.isSimulationRunning();
        if (!running) {
            mySimulationTimer.stop();
        }
        mySimulationItem.setText(running ? STOP_SIMULATION : START_SIMULATION);
    }

    // Checks every drone, saves new anomalies, redraws the main view and updates the status line.
    // Throws IllegalStateException if the database cannot be written.
    private List<AnomalyRecord> runUpdate() {
        final List<AnomalyRecord> found = myController.update();
        refreshLog();
        myMap.refresh();
        myTelemetryTable.refresh();
        myAudioAlert.alertFor(found);
        myStatusLabel.setText("Checked " + myController.getDroneCount() + " drones, "
                + myController.getActiveErrors().size() + " active errors. Last check "
                + CLOCK_FORMAT.format(Instant.now()) + " (every "
                + TelemetryGenerator.UPDATE_INTERVAL / MS_PER_SECOND + "s).");
        return found;
    }

    /**
     * Sets the controller the menus talk to.
     *
     * @param theController the controller, not null
     * @throws IllegalArgumentException if theController is null
     */
    public void setController(final MonitorController theController) {
        if (theController == null) {
            throw new IllegalArgumentException("Controller cannot be null.");
        }
        myController = theController;
        myMap.setController(theController);
        myTelemetryTable.setController(theController);
    }

    /**
     * Builds the File, Menu, Demo, Filter and Help menus and adds them to the window.
     */
    public void buildMenu() {
        final JMenuBar menuBar = new JMenuBar();

        //file logic: export the saved anomaly log to CSV, or exit
        final JMenu fileMenu = new JMenu("File");
        final JMenuItem csvExport = new JMenuItem("Save Anomaly Log to CSV...");
        csvExport.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S,
                InputEvent.CTRL_DOWN_MASK));
        csvExport.addActionListener(e -> exportAnomalyLog());
        fileMenu.add(csvExport);
        fileMenu.addSeparator();
        final JMenuItem exit = new JMenuItem("Exit");
        // closing the window runs EXIT_ON_CLOSE, the same as clicking the X
        exit.addActionListener(e -> myFrame.dispatchEvent(
                new WindowEvent(myFrame, WindowEvent.WINDOW_CLOSING)));
        fileMenu.add(exit);
        menuBar.add(fileMenu);

        final JMenu menu = new JMenu("Menu");

        //simulation logic: one item that starts or stops the live telemetry simulation
        mySimulationItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_R,
                InputEvent.CTRL_DOWN_MASK));
        mySimulationItem.addActionListener(e -> {
            if (myController.isSimulationRunning()) {
                stopSimulation();
            } else {
                startSimulation();
            }
        });
        menu.add(mySimulationItem);

        //sound logic: turns the low battery alarm and crash warning sounds on or off
        final JCheckBoxMenuItem sound = new JCheckBoxMenuItem("Sound Alerts",
                myAudioAlert.isEnabled());
        sound.addActionListener(e -> myAudioAlert.setEnabled(sound.isSelected()));
        menu.add(sound);
        menu.addSeparator();

        //update logic
        final JMenuItem update = new JMenuItem(UPDATE_TITLE);
        update.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_U, InputEvent.CTRL_DOWN_MASK));
        menu.add(update);
        update.addActionListener(e -> {
            final List<AnomalyRecord> found;
            try {
                found = runUpdate();
            } catch (final IllegalStateException ex) {
                showDatabaseError(UPDATE_TITLE, ex);
                return;
            }
            JOptionPane.showMessageDialog(myFrame,
                    "Checked " + myController.getDroneCount() + " drones.\n"
                            + found.size() + " new anomalies found.",
                    UPDATE_TITLE, JOptionPane.INFORMATION_MESSAGE);
        });


        //error logic
        final JMenuItem error = new JMenuItem(ERRORS_TITLE);
        error.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_E, InputEvent.CTRL_DOWN_MASK));
        menu.add(error);
        error.addActionListener(e -> {
            myShowingErrors = true;
            refreshLog();
        });

        //search by type logic (TCS-18): searches the saved history in the database
        final JMenuItem byType = new JMenuItem("Search By Type...");
        byType.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_T, InputEvent.CTRL_DOWN_MASK));
        menu.add(byType);
        byType.addActionListener(e -> {
            final AnomalyType choice = (AnomalyType) JOptionPane.showInputDialog(myFrame,
                    "Choose an anomaly type:", SEARCH_TYPE_TITLE,
                    JOptionPane.QUESTION_MESSAGE, null,
                    AnomalyType.values(), AnomalyType.values()[0]);
            if (choice == null) {
                return; // user cancelled
            }
            final List<AnomalyRecord> results;
            try {
                results = myController.searchByType(choice);
            } catch (final IllegalStateException ex) {
                showDatabaseError(SEARCH_TYPE_TITLE, ex);
                return;
            }
            if (results.isEmpty()) {
                JOptionPane.showMessageDialog(myFrame, "No " + choice + " anomalies recorded.",
                        SEARCH_TYPE_TITLE, JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            showScrollingMessage(SEARCH_TYPE_TITLE + ": " + choice + " (" + results.size() + ")",
                    formatRecords(results), JOptionPane.INFORMATION_MESSAGE);
        });

        //anomaly query window logic (TCS-26)
        final JMenuItem query = new JMenuItem("Anomaly Query...");
        query.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Q, InputEvent.CTRL_DOWN_MASK));
        menu.add(query);
        query.addActionListener(e -> new AnomalyQueryView(myFrame,
                new AnomalyQueryController(myController::getHistory,
                        myController::searchByDateRange)).show());

        menuBar.add(menu);

        //filter logic
        // demo logic: cause any anomaly type on demand
        menuBar.add(buildForceAnomalyMenu());

        final JMenu filterMenu = new JMenu("Filter");
        final JMenuItem showAll = new JMenuItem("Show All");
        showAll.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_A,
                InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK));
        showAll.addActionListener(e -> setFilter(r -> true, ALL_FILTER_NAME));
        filterMenu.add(showAll);
        filterMenu.add(buildFilterByIDItem());
        filterMenu.addSeparator();
        for (final AnomalyType type : AnomalyType.values()) {
            final JMenuItem item = new JMenuItem(type.name());
            item.addActionListener(e -> showAnomaliesOfType(type));
            filterMenu.add(item);
        }
        menuBar.add(filterMenu);

        //help logic
        final HelpView help = new HelpView(myFrame);
        final JMenu helpMenu = new JMenu("Help");

        final JMenuItem instructions = new JMenuItem("How to Use");
        instructions.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0));
        instructions.addActionListener(e -> help.showInstructions());
        helpMenu.add(instructions);

        final JMenuItem about = new JMenuItem("About");
        about.addActionListener(e -> help.showAbout());
        helpMenu.add(about);

        menuBar.add(helpMenu);

        myFrame.setJMenuBar(menuBar);
        myFrame.revalidate();
        myFrame.repaint();
    }

    // Asks where to save, then writes this session's anomaly log to a CSV file.
    // Ported from Hamsa Farah's Hamsa-Telemetry branch.
    private void exportAnomalyLog() {
        final JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(EXPORT_TITLE);
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files", CSV_EXTENSION));
        chooser.setSelectedFile(new File(DEFAULT_CSV_NAME));
        if (chooser.showSaveDialog(myFrame) != JFileChooser.APPROVE_OPTION) {
            return; // user cancelled
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith("." + CSV_EXTENSION)) {
            file = new File(file.getParentFile(), file.getName() + "." + CSV_EXTENSION);
        }
        if (file.exists() && JOptionPane.showConfirmDialog(myFrame,
                file.getName() + " already exists. Replace it?", EXPORT_TITLE,
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            final int count = myController.exportAnomalyLog(file.toPath());
            JOptionPane.showMessageDialog(myFrame, "Saved " + count
                    + (count == 1 ? " anomaly" : " anomalies") + " to\n" + file.getPath(),
                    EXPORT_TITLE, JOptionPane.INFORMATION_MESSAGE);
        } catch (final IllegalStateException ex) {
            // the file could not be written
            JOptionPane.showMessageDialog(myFrame, "Could not save the anomaly log.\n"
                    + ex.getMessage(), EXPORT_TITLE, JOptionPane.ERROR_MESSAGE);
        }
    }

    // Builds the Demo menu with one item per anomaly type. Each item asks for a
    // drone ID and makes that drone produce the anomaly on the next update.
    private JMenu buildForceAnomalyMenu() {
        final JMenu demoMenu = new JMenu("Demo");
        final JMenu forceMenu = new JMenu(FORCE_TITLE);
        for (final AnomalyType type : AnomalyType.values()) {
            final JMenuItem item = new JMenuItem(type.name());
            item.addActionListener(e -> forceAnomaly(type));
            forceMenu.add(item);
        }
        demoMenu.add(forceMenu);
        return demoMenu;
    }

    // Asks which drone should produce theType, then applies it right away.
    private void forceAnomaly(final AnomalyType theType) {
        if (myController == null || !myController.isSimulationRunning()) {
            JOptionPane.showMessageDialog(myFrame,
                    "Start the simulation first (Menu > " + START_SIMULATION + ").",
                    FORCE_TITLE, JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        final Integer[] ids = myController.getDrones().stream()
                .map(Drone::getDroneID).sorted().toArray(Integer[]::new);
        final Integer choice = (Integer) JOptionPane.showInputDialog(myFrame,
                "Which drone should have a " + theType.name() + "?", FORCE_TITLE,
                JOptionPane.QUESTION_MESSAGE, null, ids, ids.length > 0 ? ids[0] : null);
        if (choice == null) {
            return;
        }
        try {
            myController.forceAnomaly(choice, theType);
            // run one update now so the alert shows up immediately
            simulationTick();
        } catch (final IllegalArgumentException | IllegalStateException ex) {
            JOptionPane.showMessageDialog(myFrame, ex.getMessage(), FORCE_TITLE,
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    // Builds the menu item that asks for a drone ID and shows its anomalies
    private JMenuItem buildFilterByIDItem() {
        final JMenuItem byID = new JMenuItem("By Drone ID...");
        byID.addActionListener(e -> {
            final String input = JOptionPane.showInputDialog(myFrame, "Enter a drone ID:",
                    FILTER_ID_TITLE, JOptionPane.QUESTION_MESSAGE);
            if (input == null || input.isBlank()) {
                return;
            }
            try {
                showAnomaliesOfID(Integer.parseInt(input.trim()));
            } catch (final NumberFormatException ex) {
                JOptionPane.showMessageDialog(myFrame, "\"" + input + "\" is not a valid ID.",
                        FILTER_ID_TITLE, JOptionPane.ERROR_MESSAGE);
            }
        });
        return byID;
    }

    // Filters the main log to one anomaly type
    private void showAnomaliesOfType(final AnomalyType theType) {
        if (theType == null) {
            throw new IllegalArgumentException("Type cannot be null.");
        }
        setFilter(r -> r.getType().equals(theType.name()), theType.name());
    }

    private void showAnomaliesOfID(final int theID) {
        setFilter(r -> r.getDroneID() == theID, "Drone #" + theID);
    }


    private void setFilter(final Predicate<AnomalyRecord> theFilter, final String theName) {
        if (theFilter == null || theName == null) {
            throw new IllegalArgumentException("Filter and name cannot be null.");
        }
        myFilter = theFilter;
        myFilterName = theName;
        myShowingErrors = false;
        refreshLog();
    }


    private void refreshLog() {
        if (myShowingErrors) {
            final Set<String> errors = myController.getActiveErrors();
            myFilterLabel.setText("Showing: " + ERRORS_TITLE + " (" + errors.size() + ")");
            setLogText(errors.isEmpty() ? NO_ERRORS : String.join("\n", errors), false);
            return;
        }
        final List<AnomalyRecord> anomalies = myController.getAnomalies();
        final List<AnomalyRecord> matches = anomalies.stream().filter(myFilter).toList();
        myFilterLabel.setText("Showing: " + myFilterName + " (" + matches.size() + ")");
        if (anomalies.isEmpty()) {
            setLogText(NO_ANOMALIES, false);
        } else if (matches.isEmpty()) {
            setLogText(NO_MATCHES, false);
        } else {
            setLogText(formatRecords(matches), true);
        }
    }


    private void setLogText(final String theText, final boolean theScrollToEnd) {
        if (theText.equals(myLogArea.getText())) {
            return;
        }
        myLogArea.setText(theText);
        myLogArea.setCaretPosition(theScrollToEnd ? myLogArea.getDocument().getLength() : 0);
    }

    // shows a database error (the repository throws IllegalStateException when SQLite fails)
    private void showDatabaseError(final String theTitle, final IllegalStateException theError) {
        if (theTitle == null || theError == null) {
            throw new IllegalArgumentException("Title and error cannot be null.");
        }
        final String cause = theError.getCause() == null
                ? "" : "\n" + theError.getCause().getMessage();
        JOptionPane.showMessageDialog(myFrame, "Database error: " + theError.getMessage() + cause,
                theTitle, JOptionPane.ERROR_MESSAGE);
    }

    // formats anomaly records one per line for the main log and the search dialog
    private String formatRecords(final List<AnomalyRecord> theRecords) {
        if (theRecords == null) {
            throw new IllegalArgumentException("Records cannot be null.");
        }
        final StringBuilder text = new StringBuilder();
        for (final AnomalyRecord r : theRecords) {
            text.append(TIME_FORMAT.format(r.getTimestamp()))
                    .append(COLUMN_GAP).append("Drone #").append(r.getDroneID())
                    .append(COLUMN_GAP).append(r.getType())
                    .append(COLUMN_GAP).append(r.getDetails())
                    .append("\n");
        }
        return text.toString();
    }

    // shows long text in a dialog that scrolls instead of growing off the screen
    private void showScrollingMessage(final String theTitle, final String theText,
                                      final int theType) {
        if (theTitle == null || theText == null) {
            throw new IllegalArgumentException("Title and text cannot be null.");
        }
        final JTextArea area = new JTextArea(theText);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, LOG_FONT_SIZE));
        final JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(DIALOG_LOG_WIDTH, DIALOG_LOG_HEIGHT));
        JOptionPane.showMessageDialog(myFrame, scroll, theTitle, theType);
    }
}
