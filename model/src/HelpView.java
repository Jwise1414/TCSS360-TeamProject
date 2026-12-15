import javax.swing.*;
import java.awt.*;

/**
 * Makes windows that explain what the app does and how it works.
 */
public class HelpView {

    private static final String ABOUT_TITLE = "About";
    private static final String INSTRUCTIONS_TITLE = "How to Use";

    private static final String ABOUT_TEXT =
            "Autonomous Drone Security Monitor\n"
            + "\n"
            + "Simulates a fleet of drones, watches their telemetry for unsafe "
            + "behavior, and records every anomaly in a SQLite database.\n"
            + "\n"
            + "Detects:\n"
            + "  - Low battery (below 15%)\n"
            + "  - Sudden altitude drops (more than 30 m in one update)\n"
            + "  - Sharp turns (more than 60 degrees in one update)\n"
            + "  - Possible GPS spoofing (position jumps over 1000 m)\n"
            + "\n"
            + "TCSS 360 Team Project\n"
            + "Jason Wise, Hamsa Farah, Khalil Ahmednoor";

    private static final String INSTRUCTIONS_TEXT =
            "How to use the Drone Monitor\n"
            + "\n"
            + "Live Map\n"
            + "  The simulation starts automatically. Each dot is a drone, labeled "
            + "with its ID.\n"
            + "  Green = normal, Yellow = low battery, Red = other anomaly.\n"
            + "\n"
            + "Live Telemetry\n"
            + "  The table under the map shows every drone's position, altitude, "
            + "battery, heading, speed and status, updated every second.\n"
            + "\n"
            + "Anomaly Log\n"
            + "  New anomalies appear in the log on the right as they are detected. "
            + "Use the Filter menu to show only one type or one drone ID.\n"
            + "\n"
            + "File\n"
            + "  Save Anomaly Log to CSV - save every anomaly found since the "
            + "program started to a .csv file (opens in Excel). Older anomalies "
            + "can be found with Anomaly Query.\n"
            + "  Exit - close the program.\n"
            + "\n"
            + "Menu\n"
            + "  Start/Stop Simulation - start a new fleet or pause updates.\n"
            + "  Sound Alerts - turn audio alerts on or off. Four fast high beeps "
            + "warn of a possible crash (sudden altitude drop); two slower beeps "
            + "mean low battery.\n"
            + "  Update - run an anomaly check right now.\n"
            + "  Active Errors - list conditions happening right now.\n"
            + "  Search By Type - find saved anomalies of one type.\n"
            + "  Anomaly Query - search saved anomalies by type, drone ID and "
            + "date range (dates use yyyy-MM-dd). Leave a box empty to match anything.\n"
            + "\n"
            + "Demo\n"
            + "  Force Anomaly - pick an anomaly type and a drone, and that drone "
            + "produces the anomaly on the next update. Useful for demos and testing.";

    private static final String FONT_NAME = "Segoe UI";
    private static final int FONT_SIZE = 13;
    private static final int TEXT_PADDING = 8;
    private static final int DIALOG_WIDTH = 460;
    private static final int DIALOG_HEIGHT = 340;

    private final JFrame myFrame;

    /**
     * Creates a help view whose dialogs are centered on the given frame.
     *
     * @param theFrame the parent frame, not null
     * @throws IllegalArgumentException if theFrame is null
     */
    public HelpView(final JFrame theFrame) {
        if (theFrame == null) {
            throw new IllegalArgumentException("Frame cannot be null.");
        }
        myFrame = theFrame;
    }

    /**
     * Shows the About window with the app description, thresholds and authors.
     */
    public void showAbout() {
        display(ABOUT_TITLE, ABOUT_TEXT);
    }

    /**
     * Shows the How to Use window.
     */
    public void showInstructions() {
        display(INSTRUCTIONS_TITLE, INSTRUCTIONS_TEXT);
    }

    private void display(final String theTitle, final String theMessage) {
        final JTextArea area = new JTextArea(theMessage);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setCaretPosition(0);
        area.setFont(new Font(FONT_NAME, Font.PLAIN, FONT_SIZE));
        area.setBorder(BorderFactory.createEmptyBorder(TEXT_PADDING, TEXT_PADDING,
                TEXT_PADDING, TEXT_PADDING));

        final JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(DIALOG_WIDTH, DIALOG_HEIGHT));

        JOptionPane.showMessageDialog(myFrame, scroll, theTitle, JOptionPane.INFORMATION_MESSAGE);
    }
}
