
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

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
    private static final int UPDATE_INTERVAL = 1000;

    // Manages the background task responsible for automatically updating
    // drone telemetry at the configured interval.
    private ScheduledExecutorService myScheduler;

    // Stores scripted scenarios that will be applied during the next update.
    private final Map<Drone, Scenario> myScenarios;

    // Allows the controller to process a drone after its telemetry is updated.
    private Consumer<Drone> myTelemetryUpdateListener;

    // Allows the application to receive readable telemetry error messages.
    private Consumer<String> myErrorHandler;

    /**
     * Represents the scripted scenarios supported by the simulation.
     */
    public enum Scenario {
        NORMAL,
        LOW_BATTERY,
        SUDDEN_ALTITUDE_DROP,
        SHARP_TURN,
        GPS_LOCATION_JUMP
    }

    public TelemetryGenerator() {

        myDrones = new ArrayList<>();
        myRandom = new Random();
        myScenarios = new IdentityHashMap<>();

        // The default listener does nothing until the controller is connected.
        myTelemetryUpdateListener = theDrone -> { };

        // Report errors to the console until the application supplies a handler.
        myErrorHandler = System.err::println;

        // Populate the fleet with the initial drones required by the simulation.
        // This ensures that drone data is available before updates begin.
        initializeDrones();
    }

    /**
     * Creates the starting drones with different IDs and telemetry values.
     */
    private void initializeDrones() {

        // Initialize three drones with different starting coordinates,
        // altitudes, IDs, battery levels, orientations, and velocities.
        // These initial values provide a starting point for the simulation.
        myDrones.add(new Drone(47.60, -122.33, 100, "DRONE-01", 100, 90, 10));
        myDrones.add(new Drone(47.61, -122.34, 120, "DRONE-02", 85, 180, 12));
        myDrones.add(new Drone(47.62, -122.32, 90, "DRONE-03", 95, 270, 8));
    }

    /**
     * Updates the telemetry for every drone using its previous values.
     */
    private void updateDrones() {

        // Process every drone currently stored in the fleet.
        // Each drone receives new telemetry values based on its previous
        // state, creating continuous movement throughout the simulation.
        for (Drone drone : getDrones()) {

            try {

                // Generate small random changes to the drone's latitude.
                // Math.min and Math.max prevent the resulting coordinate
                // from exceeding the valid geographic latitude range.
                double newLatitude = Math.max(-90, Math.min(90,
                        drone.getLatitude() + randomChange(0.0001)));

                // Update longitude using a small random adjustment.
                // The result is restricted to the valid longitude range
                // to prevent the simulation from producing invalid coordinates.
                double newLongitude = Math.max(-180, Math.min(180,
                        drone.getLongitude() + randomChange(0.0001)));

                // Simulate changes in altitude by adding a random adjustment.
                // Altitude cannot fall below zero because a negative altitude
                // would not be valid for this simulation.
                double newAltitude = Math.max(0,
                        drone.getAltitude() + randomChange(5));

                // Simulate gradual battery consumption.
                // Unlike other telemetry values, battery decreases over time
                // rather than randomly increasing or decreasing.
                // Math.max ensures the battery level never drops below zero.
                double newBattery = Math.max(0,
                        drone.getBattery() - myRandom.nextDouble() * 0.05);

                // Simulate changes in the drone's orientation.
                // Adding 360 before applying modulo keeps the result within
                // the 0-359 degree range, even when the random adjustment
                // produces a negative orientation change.
                double newOrientation = (drone.getOrientation()
                        + randomChange(10) + 360) % 360;

                // Simulate changes in drone velocity.
                // Velocity can increase or decrease, but it cannot become negative.
                double newVelocity = Math.max(0,
                        drone.getVelocity() + randomChange(1));

                // Apply a scripted scenario when one has been requested.
                Scenario scenario = myScenarios.get(drone);

                if (scenario != null) {

                    switch (scenario) {

                        case LOW_BATTERY:
                            newBattery = 14.0;
                            break;

                        case SUDDEN_ALTITUDE_DROP:
                            newAltitude = Math.max(0, drone.getAltitude() - 31);
                            break;

                        case SHARP_TURN:
                            newOrientation = (drone.getOrientation() + 61) % 360;
                            break;

                        case GPS_LOCATION_JUMP:
                            newLatitude = Math.min(90,
                                    drone.getLatitude() + 0.02);
                            break;

                        case NORMAL:
                            break;
                    }
                }

                // Validate the generated telemetry before updating the drone.
                validateTelemetry(
                        newLatitude,
                        newLongitude,
                        newAltitude,
                        newBattery,
                        newOrientation,
                        newVelocity
                );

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

                // Notify the controller so it can process the updated telemetry.
                myTelemetryUpdateListener.accept(drone);

                // Remove the scenario after it has been successfully applied.
                myScenarios.remove(drone);

            } catch (RuntimeException theException) {

                // Report the error without preventing other drones from updating.
                reportError("Unable to update telemetry for a drone: "
                        + theException.getMessage());
            }
        }
    }

    /**
     * Validates telemetry values before they are applied to a drone.
     *
     * @param theLatitude latitude in decimal degrees
     * @param theLongitude longitude in decimal degrees
     * @param theAltitude altitude in meters
     * @param theBattery remaining battery percentage
     * @param theOrientation heading in degrees
     * @param theVelocity speed in meters per second
     */
    private void validateTelemetry(
            final double theLatitude,
            final double theLongitude,
            final double theAltitude,
            final double theBattery,
            final double theOrientation,
            final double theVelocity) {

        if (!Double.isFinite(theLatitude)
                || theLatitude < -90 || theLatitude > 90) {
            throw new IllegalArgumentException("Invalid latitude.");
        }

        if (!Double.isFinite(theLongitude)
                || theLongitude < -180 || theLongitude > 180) {
            throw new IllegalArgumentException("Invalid longitude.");
        }

        if (!Double.isFinite(theAltitude) || theAltitude < 0) {
            throw new IllegalArgumentException("Invalid altitude.");
        }

        if (!Double.isFinite(theBattery)
                || theBattery < 0 || theBattery > 100) {
            throw new IllegalArgumentException("Invalid battery percentage.");
        }

        if (!Double.isFinite(theOrientation)
                || theOrientation < 0 || theOrientation >= 360) {
            throw new IllegalArgumentException("Invalid orientation.");
        }

        if (!Double.isFinite(theVelocity) || theVelocity < 0) {
            throw new IllegalArgumentException("Invalid velocity.");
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
    public synchronized List<Drone> getDrones() {

        // Return a separate copy of the fleet wrapped in an unmodifiable list.
        // This prevents calling classes from adding or removing drones directly
        // from the generator's internal collection.
        return Collections.unmodifiableList(new ArrayList<>(myDrones));
    }

    /**
     * Sets a scripted scenario to be applied to a drone during its next update.
     *
     * @param theDrone drone that will receive the scenario
     * @param theScenario scenario to apply
     */
    public synchronized void setScenario(
            final Drone theDrone,
            final Scenario theScenario) {

        if (theDrone == null || !myDrones.contains(theDrone)) {
            throw new IllegalArgumentException("Drone does not belong to this fleet.");
        }

        if (theScenario == null) {
            throw new IllegalArgumentException("Scenario cannot be null.");
        }

        if (theScenario == Scenario.NORMAL) {
            myScenarios.remove(theDrone);
        } else {
            myScenarios.put(theDrone, theScenario);
        }
    }

    /**
     * Sets the listener that receives a drone after its telemetry is updated.
     *
     * @param theListener controller callback for updated telemetry
     */
    public synchronized void setTelemetryUpdateListener(
            final Consumer<Drone> theListener) {

        if (theListener == null) {
            throw new IllegalArgumentException("Telemetry listener cannot be null.");
        }

        myTelemetryUpdateListener = theListener;
    }

    /**
     * Sets the handler used to report telemetry errors.
     *
     * @param theErrorHandler handler for readable error messages
     */
    public synchronized void setErrorHandler(
            final Consumer<String> theErrorHandler) {

        if (theErrorHandler == null) {
            throw new IllegalArgumentException("Error handler cannot be null.");
        }

        myErrorHandler = theErrorHandler;
    }

    /**
     * Reports an error without allowing the error handler to stop the simulation.
     *
     * @param theMessage error message to report
     */
    private void reportError(final String theMessage) {

        try {
            myErrorHandler.accept(theMessage);
        } catch (RuntimeException theException) {
            System.err.println(theMessage);
        }
    }
}
