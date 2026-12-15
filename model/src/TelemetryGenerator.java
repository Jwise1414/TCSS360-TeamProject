import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Creates and manages the drone fleet used in the simulation.
 * This class generates initial drone data and continuously updates
 * each drone's telemetry while the simulation is running.
 */
public class TelemetryGenerator {

    // Stores all drones currently participating in the simulation.
    // Keeping this list private prevents other classes from directly
    // modifying the fleet managed by this generator.
    private final List<Drone> myDrones;

    // Generates random values used to simulate realistic changes
    // in drone location, altitude, battery, orientation, and velocity.
    private final Random myRandom;

    // Defines how frequently telemetry updates occur.
    // The interval is measured in milliseconds, with 1000 milliseconds
    // representing one second.
    public static final int UPDATE_INTERVAL = 1000;

    /** Chance per drone per update that a scripted anomaly event happens. */
    private static final double EVENT_CHANCE = 0.015;

    /** Meters in one degree of latitude. */
    private static final double METERS_PER_DEGREE = 111_320.0;

    /** Altitude drones try to return to after a drop, in meters. */
    private static final double CRUISE_ALTITUDE = 100.0;

    /** Fraction of the gap to cruise altitude closed each update. */
    private static final double ALTITUDE_RECOVERY = 0.05;

    /** How far (meters) a drone may wander from its start before it turns back. */
    private static final double HOME_RADIUS_METERS = 1500.0;

    /** Largest heading change (degrees) per update when steering home. */
    private static final double HOME_TURN_DEGREES = 8.0;

    private static final double MIN_VELOCITY = 4.0;
    private static final double MAX_VELOCITY = 20.0;
    private static final double MAX_BATTERY_DRAIN = 0.1;

    // Ranges for scripted anomaly events. Each minimum is far enough above the
    // AnomalyDetector threshold that the normal random changes added in the same
    // update cannot pull it back under the threshold.
    private static final double MIN_EVENT_DROP = 45.0;
    private static final double MAX_EVENT_DROP = 80.0;
    private static final double MIN_EVENT_TURN = 80.0;
    private static final double MAX_EVENT_TURN = 150.0;
    private static final double MIN_EVENT_JUMP_DEGREES = 0.012;
    private static final double MAX_EVENT_JUMP_DEGREES = 0.02;

    /** The kinds of scripted anomaly events. */
    private enum Event { ALTITUDE_DROP, SHARP_TURN, GPS_SPOOF }

    // Manages the background task responsible for automatically updating
    // drone telemetry at the configured interval.
    private ScheduledExecutorService myScheduler;

    // Starting position of each drone, keyed by drone ID ({x = longitude, y = latitude}),
    // so drones can be steered back instead of wandering off the map.
    private final Map<Integer, Point2D.Double> myHomes = new HashMap<>();

    // True positions of drones whose GPS is being spoofed this update, keyed by drone ID.
    // On the next update the drone's reported position returns to its true position.
    private final Map<Integer, Point2D.Double> mySpoofed = new HashMap<>();

    /** Battery level (percent) a drone is set to when LOW_BATTERY is forced. */
    private static final double FORCED_LOW_BATTERY = 10.0;

    // Anomalies requested through forceAnomaly, keyed by drone ID.
    // Each one is applied on that drone's next update and then removed.
    private final Map<Integer, AnomalyType> myForced = new HashMap<>();

    /**
     * Creates a generator with a fleet of simulated drones and a new random source.
     */
    public TelemetryGenerator() {
        this(new Random());
    }

    /**
     * Creates a generator with a specific random source (useful for tests,
     * where a seeded Random gives the same telemetry every run).
     *
     * @param theRandom the random source, not null
     * @throws IllegalArgumentException if theRandom is null
     */
    public TelemetryGenerator(final Random theRandom) {
        if (theRandom == null) {
            throw new IllegalArgumentException("Random cannot be null.");
        }

        myDrones = new ArrayList<>();
        myRandom = theRandom;

        // Populate the fleet with the initial drones required by the simulation.
        // This ensures that drone data is available before updates begin.
        initializeDrones();
        for (final Drone drone : myDrones) {
            myHomes.put(drone.getDroneID(),
                    new Point2D.Double(drone.getLongitude(), drone.getLatitude()));
        }
    }

    /**
     * Advances the simulation by one update interval. Use this when the caller
     */
    public synchronized void step() {
        updateDrones();
    }

    /**
     * Makes a drone produce the given anomaly on its next update. Used for
     * demos and testing, so each anomaly can be shown on demand instead of
     * waiting for a random event.
     *
     * @param theDroneID the ID of a drone in this simulation
     * @param theType the anomaly to cause, not null
     * @throws IllegalArgumentException if theType is null or no drone has theDroneID
     */
    public synchronized void forceAnomaly(final int theDroneID, final AnomalyType theType) {
        if (theType == null) {
            throw new IllegalArgumentException("Anomaly type cannot be null.");
        }
        if (!myHomes.containsKey(theDroneID)) {
            throw new IllegalArgumentException("No drone with ID " + theDroneID + ".");
        }
        myForced.put(theDroneID, theType);
    }

    /**
     * Creates the starting drones with different IDs and telemetry values.
     */
    private void initializeDrones() {

        // Initialize four drones with different starting coordinates,
        // altitudes, IDs, battery levels, orientations, and velocities.
        // These initial values provide a starting point for the simulation.
        myDrones.add(new Drone(47.60, -122.33, 100, 1, 100, 90, 10));
        myDrones.add(new Drone(47.61, -122.34, 120, 2, 85, 180, 12));
        myDrones.add(new Drone(47.62, -122.32, 90, 3, 95, 270, 8));

        // Drone 4 starts with a weak battery so the low-battery alert
        // can be seen within a few minutes of starting the simulation.
        myDrones.add(new Drone(47.605, -122.315, 110, 4, 22, 45, 11));
    }

    /**
     * Updates the telemetry for every drone using its previous values.
     */
    private void updateDrones() {

        // Process every drone currently stored in the fleet.
        // Each drone receives new telemetry values based on its previous
        // state, creating continuous movement throughout the simulation.
        for (Drone drone : myDrones) {
            final int id = drone.getDroneID();

            // If last update was a GPS spoof, start from the true position again.
            final Point2D.Double truePosition = mySpoofed.remove(id);
            double latitude = truePosition == null ? drone.getLatitude() : truePosition.y;
            double longitude = truePosition == null ? drone.getLongitude() : truePosition.x;

            // Simulate changes in the drone's orientation.
            // Adding 360 before applying modulo keeps the result within
            // the 0-359 degree range, even when the random adjustment
            // produces a negative orientation change.
            double newOrientation = (drone.getOrientation()
                    + randomChange(10) + steerHome(id, latitude, longitude,
                    drone.getOrientation()) + 360) % 360;

            // Simulate changes in drone velocity, kept within a realistic range.
            double newVelocity = Math.max(MIN_VELOCITY, Math.min(MAX_VELOCITY,
                    drone.getVelocity() + randomChange(1)));

            // Move the drone along its heading: velocity is meters per second,
            // so it travels velocity * interval meters this update.
            // Heading 0 is north and 90 is east.
            final double meters = newVelocity * UPDATE_INTERVAL / 1000.0;
            final double radians = Math.toRadians(newOrientation);
            latitude += meters * Math.cos(radians) / METERS_PER_DEGREE;
            longitude += meters * Math.sin(radians)
                    / (METERS_PER_DEGREE * Math.cos(Math.toRadians(latitude)));

            // Simulate changes in altitude by adding a random adjustment and
            // easing back toward cruise altitude after a drop.
            // Altitude cannot fall below zero because a negative altitude
            // would not be valid for this simulation.
            double newAltitude = drone.getAltitude() + randomChange(5)
                    + (CRUISE_ALTITUDE - drone.getAltitude()) * ALTITUDE_RECOVERY;

            // Simulate gradual battery consumption.
            // Unlike other telemetry values, battery decreases over time
            // rather than randomly increasing or decreasing.
            // Math.max ensures the battery level never drops below zero.
            double newBattery = Math.max(0,
                    drone.getBattery() - myRandom.nextDouble() * MAX_BATTERY_DRAIN);

            // A forced anomaly replaces the random event for this update,
            // otherwise occasionally add a scripted anomaly event.
            final AnomalyType forced = myForced.remove(id);
            Event event = null;
            if (forced != null) {
                switch (forced) {
                    case LOW_BATTERY:
                        newBattery = Math.min(newBattery, FORCED_LOW_BATTERY);
                        break;
                    case SUDDEN_ALTITUDE_DROP:
                        event = Event.ALTITUDE_DROP;
                        break;
                    case SHARP_TURN:
                        event = Event.SHARP_TURN;
                        break;
                    case GPS_LOCATION_JUMP:
                        event = Event.GPS_SPOOF;
                        break;
                    default:
                        break;
                }
            } else if (myRandom.nextDouble() < EVENT_CHANCE) {
                event = Event.values()[myRandom.nextInt(Event.values().length)];
            }
            if (event != null) {
                switch (event) {
                    case ALTITUDE_DROP:
                        newAltitude -= randomBetween(MIN_EVENT_DROP, MAX_EVENT_DROP);
                        break;
                    case SHARP_TURN:
                        newOrientation = (newOrientation + randomSign()
                                * randomBetween(MIN_EVENT_TURN, MAX_EVENT_TURN) + 360) % 360;
                        break;
                    case GPS_SPOOF:
                        // report a false position for one update, then return to the true one
                        mySpoofed.put(id, new Point2D.Double(longitude, latitude));
                        latitude += randomSign()
                                * randomBetween(MIN_EVENT_JUMP_DEGREES, MAX_EVENT_JUMP_DEGREES);
                        longitude += randomSign()
                                * randomBetween(MIN_EVENT_JUMP_DEGREES, MAX_EVENT_JUMP_DEGREES);
                        break;
                    default:
                        break;
                }
            }

            // Math.min and Math.max prevent the coordinates and altitude
            // from going outside their valid ranges.
            final double newLatitude = Math.max(-90, Math.min(90, latitude));
            final double newLongitude = Math.max(-180, Math.min(180, longitude));
            newAltitude = Math.max(0, newAltitude);

            // Pass all newly calculated telemetry values to the Drone object.
            // The Drone class is responsible for storing the updated values,
            // keeping the drone's current state synchronized with the simulation.
            drone.updateTelemetry(
                    newLatitude,
                    newLongitude,
                    newAltitude,
                    newBattery,
                    newOrientation,
                    newVelocity
            );
        }
    }

    /**
     * Returns a random change between a negative and positive limit.
     *
     * @param theLimit maximum magnitude of the random change
     * @return a random value between negative and positive limit
     */
    private double randomChange(final double theLimit) {

        // Generate a random value within the supplied range.
        // For example, a limit of 5 produces a value between -5 and 5.
        // This allows different telemetry properties to change by
        // different amounts depending on the value passed into this method.
        return myRandom.nextDouble(-theLimit, theLimit);
    }

    // Random value between theMin (inclusive) and theMax (exclusive).
    private double randomBetween(final double theMin, final double theMax) {
        return myRandom.nextDouble(theMin, theMax);
    }

    // Randomly 1 or -1.
    private int randomSign() {
        return myRandom.nextBoolean() ? 1 : -1;
    }

    // When a drone is farther than HOME_RADIUS_METERS from where it started,
    // returns a small heading change (at most HOME_TURN_DEGREES) that turns it
    // back toward its start; otherwise returns 0.
    private double steerHome(final int theID, final double theLatitude,
                             final double theLongitude, final double theHeading) {
        final Point2D.Double home = myHomes.get(theID);
        if (home == null) {
            return 0;
        }
        final double north = (home.y - theLatitude) * METERS_PER_DEGREE;
        final double east = (home.x - theLongitude) * METERS_PER_DEGREE
                * Math.cos(Math.toRadians(theLatitude));
        if (Math.hypot(north, east) <= HOME_RADIUS_METERS) {
            return 0;
        }
        final double bearingHome = Math.toDegrees(Math.atan2(east, north));
        // signed difference in the range -180 to 180
        final double difference = ((bearingHome - theHeading) % 360 + 540) % 360 - 180;
        return Math.max(-HOME_TURN_DEGREES, Math.min(HOME_TURN_DEGREES, difference));
    }

    /**
     * Starts automatically updating drone telemetry at the configured interval.
     */
    public synchronized void startSimulation() {

        // Prevent multiple background schedulers from running simultaneously.
        // If a scheduler already exists and has not been shut down,
        // the simulation is already running, so no additional scheduler is needed.
        if (myScheduler != null && !myScheduler.isShutdown()) {
            return;
        }

        // Create a single-threaded scheduler to handle telemetry updates.
        // Using a dedicated background thread allows the simulation to update
        // without blocking the main application thread.
        myScheduler = Executors.newSingleThreadScheduledExecutor();

        // Schedule the telemetry update task to run repeatedly.
        // The initial delay is zero, so the first update happens immediately.
        // Subsequent updates occur at the configured interval.
        myScheduler.scheduleAtFixedRate(
                this::updateDrones,
                0,
                UPDATE_INTERVAL,
                TimeUnit.MILLISECONDS
        );
    }

    /**
     * Stops the automatic telemetry updates when the simulation is finished.
     */
    public synchronized void stopSimulation() {

        // Check whether a scheduler currently exists before attempting
        // to shut it down.
        if (myScheduler != null) {

            // Interrupt pending scheduled tasks and stop the background
            // scheduler so that no additional telemetry updates are performed.
            myScheduler.shutdownNow();

            // Reset the scheduler reference to indicate that the simulation
            // is no longer running and allow it to be started again later.
            myScheduler = null;
        }
    }

    /**
     * Provides access to the drones currently participating in the simulation.
     *
     * @return an unmodifiable copy of the current drone list
     */
    public List<Drone> getDrones() {

        // Return a separate copy of the fleet wrapped in an unmodifiable list.
        // This prevents calling classes from adding or removing drones directly
        // from the generator's internal collection.
        return Collections.unmodifiableList(new ArrayList<>(myDrones));
    }
}
