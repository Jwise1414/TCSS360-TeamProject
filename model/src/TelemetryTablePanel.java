import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Table of the current telemetry for every drone, one row per drone,
 * sorted by drone ID. Call {@link #refresh()} after each telemetry update
 * to show the latest values.
 */
public final class TelemetryTablePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String[] COLUMNS = {
        "Drone", "Latitude", "Longitude", "Altitude (m)", "Battery (%)",
        "Heading (°)", "Speed (m/s)", "Status"
    };

    /** Index of the Status column, which gets the widest share of space. */
    private static final int STATUS_COLUMN = COLUMNS.length - 1;
    private static final int STATUS_WIDTH = 220;
    private static final int OTHER_WIDTH = 80;

    private static final String NORMAL_STATUS = "Normal";

    private static final Color BACKGROUND = new Color(0x15181C);
    private static final Color HEADER_BACKGROUND = new Color(0x2C323A);
    private static final Color GRID = new Color(0x2C323A);
    private static final Color TEXT = new Color(0xE6E8EB);
    private static final Color WARNING = new Color(0xE3B341);
    private static final Color DANGER = new Color(0xF85149);

    private static final String FONT_NAME = "Segoe UI";
    private static final int FONT_SIZE = 12;
    private static final int ROW_HEIGHT = 22;
    private static final int VISIBLE_ROWS = 5;

    /** Read-only table model: the user cannot edit telemetry values. */
    private final DefaultTableModel myModel = new DefaultTableModel(COLUMNS, 0) {
        private static final long serialVersionUID = 1L;

        /**
         * Keeps telemetry cells read-only.
         * @param theRow the row index
         * @param theColumn the column index
         * @return false, so no cell can be edited
         */
        @Override
        public boolean isCellEditable(final int theRow, final int theColumn) {
            return false;
        }
    };

    private transient MonitorController myController;

    /** Creates an empty telemetry table. */
    public TelemetryTablePanel() {
        super(new BorderLayout());
        setOpaque(false);

        final JTable table = new JTable(myModel);
        table.setFont(new Font(FONT_NAME, Font.PLAIN, FONT_SIZE));
        table.setRowHeight(ROW_HEIGHT);
        table.setBackground(BACKGROUND);
        table.setForeground(TEXT);
        table.setGridColor(GRID);
        table.setFillsViewportHeight(true);
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        table.getTableHeader().setReorderingAllowed(false);
        styleHeader(table.getTableHeader());

        final DefaultTableCellRenderer renderer = new StatusRenderer();
        for (int i = 0; i < COLUMNS.length; i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(renderer);
            table.getColumnModel().getColumn(i).setPreferredWidth(
                    i == STATUS_COLUMN ? STATUS_WIDTH : OTHER_WIDTH);
        }

        final JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(BACKGROUND);
        scroll.setBorder(BorderFactory.createLineBorder(GRID));
        scroll.setPreferredSize(new Dimension(0,
                ROW_HEIGHT * (VISIBLE_ROWS + 1) + 4));
        add(scroll, BorderLayout.CENTER);
    }

    /**
     * Sets the controller the table reads drones from.
     *
     * @param theController the controller, not null
     * @throws IllegalArgumentException if theController is null
     */
    public void setController(final MonitorController theController) {
        if (theController == null) {
            throw new IllegalArgumentException("Controller cannot be null.");
        }
        myController = theController;
        refresh();
    }

    /**
     * Reads the latest drones and statuses from the controller and fills the table.
     */
    public void refresh() {
        if (myController == null) {
            return;
        }
        final List<Drone> drones = myController.getDrones();
        drones.sort(Comparator.comparingInt(Drone::getDroneID));
        final Map<Integer, Set<AnomalyType>> active = myController.getActiveTypesByDrone();

        // update rows in place so the table does not flicker each second
        myModel.setRowCount(drones.size());
        for (int row = 0; row < drones.size(); row++) {
            final Drone drone = drones.get(row);
            final Object[] values = {
                drone.getDroneID(),
                String.format("%.5f", drone.getLatitude()),
                String.format("%.5f", drone.getLongitude()),
                String.format("%.1f", drone.getAltitude()),
                String.format("%.1f", drone.getBattery()),
                String.format("%.1f", drone.getOrientation()),
                String.format("%.1f", drone.getVelocity()),
                statusText(active.get(drone.getDroneID()))
            };
            for (int column = 0; column < values.length; column++) {
                myModel.setValueAt(values[column], row, column);
            }
        }
    }

    private static String statusText(final Set<AnomalyType> theActive) {
        if (theActive == null || theActive.isEmpty()) {
            return NORMAL_STATUS;
        }
        final StringBuilder text = new StringBuilder();
        for (final AnomalyType type : theActive) {
            if (!text.isEmpty()) {
                text.append(", ");
            }
            text.append(type.name());
        }
        return text.toString();
    }

    private static void styleHeader(final JTableHeader theHeader) {
        final DefaultTableCellRenderer headerRenderer = new DefaultTableCellRenderer();
        headerRenderer.setBackground(HEADER_BACKGROUND);
        headerRenderer.setForeground(TEXT);
        headerRenderer.setFont(new Font(FONT_NAME, Font.BOLD, FONT_SIZE));
        headerRenderer.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
        theHeader.setDefaultRenderer(headerRenderer);
    }

    /**
     * Colors each drone's Status cell like its dot on the map: amber for low
     * battery only, red for any other anomaly.
     */
    private static final class StatusRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        /**
         * Colors the Status cell by how serious the drone's anomalies are.
         * @param theTable the table being drawn
         * @param theValue the cell value
         * @param theSelected whether the cell is selected
         * @param theFocused whether the cell has focus
         * @param theRow the row index
         * @param theColumn the column index
         * @return the component used to draw the cell
         */
        @Override
        public Component getTableCellRendererComponent(final JTable theTable,
                                                       final Object theValue,
                                                       final boolean theSelected,
                                                       final boolean theFocused,
                                                       final int theRow,
                                                       final int theColumn) {
            super.getTableCellRendererComponent(theTable, theValue, false, false,
                    theRow, theColumn);
            setBackground(BACKGROUND);
            setForeground(TEXT);
            if (theColumn == STATUS_COLUMN && !NORMAL_STATUS.equals(theValue)) {
                final boolean batteryOnly = AnomalyType.LOW_BATTERY.name().equals(theValue);
                setForeground(batteryOnly ? WARNING : DANGER);
            }
            setHorizontalAlignment(theColumn == STATUS_COLUMN ? LEFT : RIGHT);
            return this;
        }
    }
}
