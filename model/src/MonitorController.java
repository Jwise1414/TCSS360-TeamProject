
package src;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MonitorController {

    // Stores the drones currently participating in the simulation.
    // Each drone is identified by its unique text ID.
    private final Map<String, Drone> myDrones = new HashMap<>();

    // Handles saving and retrieving anomaly records from SQLite.
    private final AnomalyRepository myAnomalyRepository;

    // Provides simulated telemetry updates to the controller.
    private TelemetryGenerator myTelemetryGenerator;

    // Displays the current drone telemetry and anomaly log.
    private MonitorDashboard myDashboard;

    public MonitorController(final AnomalyRepository theRepository) {

        if (theRepository == null) {
            throw new IllegalArgumentException("Repository cannot be null.");
        }

        myAnomalyRepository = theRepository;
    }

    /**
     * Adds a drone to the collection managed by the controller.
     *
     * @param theDrone drone to register
     */
    public synchronized void addDrone(final Drone theDrone) {

        if (theDrone == null) {
            throw new IllegalArgumentException("Drone cannot be null.");
        }

        String droneID = theDrone.getDroneID();

        if (droneID == null || droneID.isBlank()) {
            throw new IllegalArgumentException("Drone ID cannot be empty.");
        }

        if (myDrones.containsKey(droneID)) {
            throw new IllegalArgumentException(
                    "A drone with this ID is already registered.");
        }

        myDrones.put(droneID, theDrone);
    }

    /**
     * Retrieves a drone using its unique text ID.
     *
     * @param theID ID of the drone to retrieve
     * @return matching drone, or null if no drone is found
     */
    public synchronized Drone getDrone(final String theID) {

        if (theID == null || theID.isBlank()) {
            throw new IllegalArgumentException("Drone ID cannot be empty.");
        }

        return myDrones.get(theID);
    }

    /**
     * Provides access to the drones currently managed by the controller.
     *
     * @return an unmodifiable copy of the registered drones
     */
    public synchronized List<Drone> getDrones() {

        return Collections.unmodifiableList(
                new ArrayList<>(myDrones.values()));
    }

    /**
     * Connects the telemetry generator to the controller.
     *
     * @param theGenerator telemetry generator used by the simulation
     */
    public synchronized void setTelemetryGenerator(
            final TelemetryGenerator theGenerator) {

        if (theGenerator == null) {
            throw new IllegalArgumentException(
                    "Telemetry generator cannot be null.");
        }

        myTelemetryGenerator = theGenerator;

        // Register the controller to receive updated drone telemetry.
        myTelemetryGenerator.setTelemetryUpdateListener(
                this::processTelemetryUpdate);
    }

    /**
     * Connects the dashboard to the controller.
     *
     * @param theDashboard dashboard that displays simulation information
     */
    public synchronized void setDashboard(
            final MonitorDashboard theDashboard) {

        if (theDashboard == null) {
            throw new IllegalArgumentException("Dashboard cannot be null.");
        }

        myDashboard = theDashboard;

        // Display the drones already registered with the controller.
        myDashboard.updateDrones(getDrones());
    }

    /**
     * Processes a drone after its telemetry has been updated.
     *
     * @param theDrone drone with updated telemetry
     */
    private void processTelemetryUpdate(final Drone theDrone) {

        if (theDrone == null) {
            return;
        }

        synchronized (this) {

            myDrones.put(theDrone.getDroneID(), theDrone);

            if (myDashboard != null) {
                myDashboard.updateDrones(getDrones());
            }
        }

        // Anomaly detection and persistence will be connected here
        // when the AnomalyDetector class is integrated.
    }

    /**
     * Starts the telemetry simulation.
     */
    public synchronized void startSimulation() {

        if (myTelemetryGenerator == null) {
            throw new IllegalStateException(
                    "Telemetry generator has not been connected.");
        }

        myTelemetryGenerator.startSimulation();
    }

    /**
     * Stops the simulation when the application is finished.
     */
    public synchronized void shutdown() {

        if (myTelemetryGenerator != null) {
            myTelemetryGenerator.stopSimulation();
        }
    }

    /**
     * Exports all stored anomaly records to a CSV file.
     *
     * @param theFilePath destination of the CSV file
     */
    public void exportAnomalyLog(final Path theFilePath) {

        if (theFilePath == null) {
            throw new IllegalArgumentException(
                    "Export file path cannot be null.");
        }

        // Retrieve all stored anomaly records from the repository.
        List<AnomalyRecord> records = myAnomalyRepository.getAll();

        try (BufferedWriter writer = Files.newBufferedWriter(
                theFilePath,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE)) {

            // Write the required CSV column headings.
            writer.write("DroneID,Timestamp,Type,Details");
            writer.newLine();

            // Write each stored anomaly as a separate CSV row.
            for (AnomalyRecord record : records) {

                if (record == null) {
                    continue;
                }

                writer.write(record.toCSVRow());
                writer.newLine();
            }

        } catch (IOException theException) {

            throw new IllegalStateException(
                    "Error exporting anomaly log.", theException);
        }
    }
}
