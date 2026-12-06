import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.ToolTipManager;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Live map of the drone fleet. Each drone is drawn as a dot at its GPS
 * position with its ID next to it. The dot is green when the drone is
 * normal, amber for low battery and red for an unsafe maneuver or possible
 * GPS spoofing. The map zooms to fit the fleet and shows a drone's full
 * telemetry when the mouse hovers over it.
 *
 * <p>The panel redraws itself on a timer, reading the drones from the
 * controller each time, so it always shows the latest telemetry.</p>
 */
public final class DroneMapPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    /** How often the map reads the drones and redraws, in milliseconds. */
    private static final int REFRESH_MS = 500;

    /** Above this many drones, IDs are not drawn (they would overlap). */
    private static final int LABEL_LIMIT = 50;

    /** Smallest span of the map in degrees, so a single drone is not infinitely zoomed. */
    private static final double MIN_SPAN_DEGREES = 0.005;

    /** Extra space around the fleet, as a fraction of its span. */
    private static final double BOUNDS_PADDING = 0.12;

    /** About how many grid lines to draw along each axis. */
    private static final int TARGET_GRID_LINES = 5;

    /** How close (in pixels) the mouse must be to a drone to show its tooltip. */
    private static final int HOVER_RADIUS = 10;

    private static final int MARGIN = 36;
    private static final int DOT_SIZE = 10;
    private static final int SMALL_DOT_SIZE = 3;
    private static final int LABEL_GAP = 4;
    private static final int PREFERRED_WIDTH = 520;
    private static final int PREFERRED_HEIGHT = 420;
    private static final int FONT_SIZE = 11;

    private static final Color BACKGROUND = new Color(0x15181C);
    private static final Color GRID = new Color(0x2C323A);
    private static final Color GRID_TEXT = new Color(0x7D8792);
    private static final Color TEXT = new Color(0xE6E8EB);
    private static final Color NORMAL = new Color(0x3FB950);
    private static final Color WARNING = new Color(0xE3B341);
    private static final Color DANGER = new Color(0xF85149);

    private static final String FONT_NAME = "Segoe UI";
    private static final String EMPTY_MESSAGE =
            "No drones. Choose Start Simulation from the Menu.";

    /** Drones and statuses read on the last refresh. */
    private transient List<Drone> myDrones = Collections.emptyList();
    private transient Map<Integer, Set<AnomalyType>> myActive = Collections.emptyMap();

    /** Screen positions from the last paint, used to find the drone under the mouse. */
    private int[] myScreenX = new int[0];
    private int[] myScreenY = new int[0];

    private transient MonitorController myController;

    /** Creates the map and starts its refresh timer. */
    public DroneMapPanel() {
        super();
        setBackground(BACKGROUND);
        setPreferredSize(new Dimension(PREFERRED_WIDTH, PREFERRED_HEIGHT));
        ToolTipManager.sharedInstance().registerComponent(this);
        final Timer timer = new Timer(REFRESH_MS, e -> refresh());
        timer.start();
    }

    /**
     * Sets the controller the map reads drones from.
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
     * Reads the latest drones and statuses from the controller and redraws the map.
     */
    public void refresh() {
        if (myController == null) {
            return;
        }
        myDrones = myController.getDrones();
        myActive = myController.getActiveTypesByDrone();
        repaint();
    }

    @Override
    protected void paintComponent(final Graphics theGraphics) {
        super.paintComponent(theGraphics);
        final Graphics2D g = (Graphics2D) theGraphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(FONT_NAME, Font.PLAIN, FONT_SIZE));

        if (myDrones.isEmpty()) {
            myScreenX = new int[0];
            myScreenY = new int[0];
            g.setColor(GRID_TEXT);
            final FontMetrics metrics = g.getFontMetrics();
            g.drawString(EMPTY_MESSAGE, (getWidth() - metrics.stringWidth(EMPTY_MESSAGE)) / 2,
                    getHeight() / 2);
        } else {
            final Projection projection = new Projection(myDrones, getWidth(), getHeight());
            drawGrid(g, projection);
            drawDrones(g, projection);
        }
        g.dispose();
    }

    // Draws faint latitude/longitude lines at round numbers, labeled on the left and bottom.
    private void drawGrid(final Graphics2D theG, final Projection theP) {
        final FontMetrics metrics = theG.getFontMetrics();

        final double lonStep = niceStep((theP.myMaxLon - theP.myMinLon) / TARGET_GRID_LINES);
        for (double lon = Math.ceil(theP.myMinLon / lonStep) * lonStep;
             lon <= theP.myMaxLon; lon += lonStep) {
            final int x = theP.x(lon);
            theG.setColor(GRID);
            theG.drawLine(x, 0, x, getHeight());
            final String label = formatDegrees(lon, lonStep);
            final int labelLeft = x - metrics.stringWidth(label) / 2;
            if (labelLeft >= 0 && labelLeft + metrics.stringWidth(label) <= getWidth()) {
                theG.setColor(GRID_TEXT);
                theG.drawString(label, labelLeft, getHeight() - metrics.getDescent() - 2);
            }
        }

        final double latStep = niceStep((theP.myMaxLat - theP.myMinLat) / TARGET_GRID_LINES);
        for (double lat = Math.ceil(theP.myMinLat / latStep) * latStep;
             lat <= theP.myMaxLat; lat += latStep) {
            final int y = theP.y(lat);
            theG.setColor(GRID);
            theG.drawLine(0, y, getWidth(), y);
            theG.setColor(GRID_TEXT);
            theG.drawString(formatDegrees(lat, latStep), 4, y - 3);
        }
    }

    // Draws each drone as a dot with its ID beside it (IDs only for small fleets).
    private void drawDrones(final Graphics2D theG, final Projection theP) {
        final int count = myDrones.size();
        final boolean labels = count <= LABEL_LIMIT;
        final int size = labels ? DOT_SIZE : SMALL_DOT_SIZE;
        final FontMetrics metrics = theG.getFontMetrics();
        final int[] screenX = new int[count];
        final int[] screenY = new int[count];
        for (int i = 0; i < count; i++) {
            final Drone drone = myDrones.get(i);
            final int x = theP.x(drone.getLongitude());
            final int y = theP.y(drone.getLatitude());
            screenX[i] = x;
            screenY[i] = y;
            theG.setColor(statusColor(myActive.get(drone.getDroneID())));
            theG.fillOval(x - size / 2, y - size / 2, size, size);
            if (labels) {
                theG.setColor(TEXT);
                theG.drawString(String.valueOf(drone.getDroneID()),
                        x + size / 2 + LABEL_GAP, y + metrics.getAscent() / 2 - 1);
            }
        }
        myScreenX = screenX;
        myScreenY = screenY;
    }

    /**
     * Shows the telemetry of the drone nearest the mouse, if one is close enough.
     */
    @Override
    public String getToolTipText(final MouseEvent theEvent) {
        final int index = droneAt(theEvent.getX(), theEvent.getY());
        if (index < 0) {
            return null;
        }
        final Drone drone = myDrones.get(index);
        final Set<AnomalyType> active = myActive.get(drone.getDroneID());
        return "<html><b>Drone " + drone.getDroneID() + "</b><br>"
                + String.format("Lat/Lon: %.5f, %.5f<br>", drone.getLatitude(),
                        drone.getLongitude())
                + String.format("Altitude: %.1f m<br>", drone.getAltitude())
                + String.format("Battery: %.1f%%<br>", drone.getBattery())
                + String.format("Heading: %.1f&deg;<br>", drone.getOrientation())
                + String.format("Speed: %.1f<br>", drone.getVelocity())
                + "Status: " + (active == null || active.isEmpty() ? "Normal" : active)
                + "</html>";
    }

    // Index of the drone drawn closest to (x, y) within HOVER_RADIUS, or -1 if none.
    private int droneAt(final int theX, final int theY) {
        final int[] screenX = myScreenX;
        final int[] screenY = myScreenY;
        final int limit = Math.min(screenX.length, myDrones.size());
        int best = -1;
        int bestDistance = HOVER_RADIUS * HOVER_RADIUS;
        for (int i = 0; i < limit; i++) {
            final int dx = screenX[i] - theX;
            final int dy = screenY[i] - theY;
            final int distance = dx * dx + dy * dy;
            if (distance <= bestDistance) {
                best = i;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static Color statusColor(final Set<AnomalyType> theActive) {
        if (theActive == null || theActive.isEmpty()) {
            return NORMAL;
        }
        if (theActive.size() == 1 && theActive.contains(AnomalyType.LOW_BATTERY)) {
            return WARNING;
        }
        return DANGER;
    }

    // Rounds a raw step up to 1, 2 or 5 times a power of ten so grid lines land on round numbers.
    private static double niceStep(final double theRaw) {
        final double exponent = Math.floor(Math.log10(theRaw));
        final double power = Math.pow(10, exponent);
        final double fraction = theRaw / power;
        final double nice;
        if (fraction < 1.5) {
            nice = 1;
        } else if (fraction < 3) {
            nice = 2;
        } else if (fraction < 7) {
            nice = 5;
        } else {
            nice = 10;
        }
        return nice * power;
    }

    private static String formatDegrees(final double theValue, final double theStep) {
        final int decimals = Math.max(0, (int) Math.ceil(-Math.log10(theStep)));
        return String.format("%." + decimals + "f°", theValue);
    }

    /**
     * Converts latitude/longitude to pixels for one paint. Longitude is scaled
     * by the cosine of the middle latitude so distances look the same in both
     * directions, and the fleet is centered in the panel.
     */
    private static final class Projection {
        private final double myMinLat;
        private final double myMaxLat;
        private final double myMinLon;
        private final double myMaxLon;
        private final double myScale;
        private final double myLonFactor;
        private final double myOffsetX;
        private final double myOffsetY;

        Projection(final List<Drone> theDrones, final int theWidth, final int theHeight) {
            double minLat = Double.MAX_VALUE;
            double maxLat = -Double.MAX_VALUE;
            double minLon = Double.MAX_VALUE;
            double maxLon = -Double.MAX_VALUE;
            for (final Drone drone : theDrones) {
                minLat = Math.min(minLat, drone.getLatitude());
                maxLat = Math.max(maxLat, drone.getLatitude());
                minLon = Math.min(minLon, drone.getLongitude());
                maxLon = Math.max(maxLon, drone.getLongitude());
            }
            myLonFactor = Math.max(0.01, Math.cos(Math.toRadians((minLat + maxLat) / 2)));

            final double latSpan = Math.max(MIN_SPAN_DEGREES, maxLat - minLat)
                    * (1 + 2 * BOUNDS_PADDING);
            final double lonSpan = Math.max(MIN_SPAN_DEGREES / myLonFactor, maxLon - minLon)
                    * (1 + 2 * BOUNDS_PADDING);
            final double centerLat = (minLat + maxLat) / 2;
            final double centerLon = (minLon + maxLon) / 2;

            final int usableWidth = Math.max(1, theWidth - 2 * MARGIN);
            final int usableHeight = Math.max(1, theHeight - 2 * MARGIN);
            myScale = Math.min(usableWidth / (lonSpan * myLonFactor), usableHeight / latSpan);
            myOffsetX = theWidth / 2.0 - centerLon * myLonFactor * myScale;
            myOffsetY = theHeight / 2.0 + centerLat * myScale;

            // the whole panel is usually larger than the fleet; these are its edges,
            // so grid lines cover the full panel
            myMaxLat = latitudeAt(0);
            myMinLat = latitudeAt(theHeight);
            myMinLon = longitudeAt(0);
            myMaxLon = longitudeAt(theWidth);
        }

        private double latitudeAt(final int theY) {
            return (myOffsetY - theY) / myScale;
        }

        private double longitudeAt(final int theX) {
            return (theX - myOffsetX) / (myLonFactor * myScale);
        }

        int x(final double theLongitude) {
            return (int) Math.round(myOffsetX + theLongitude * myLonFactor * myScale);
        }

        int y(final double theLatitude) {
            return (int) Math.round(myOffsetY - theLatitude * myScale);
        }
    }
}
