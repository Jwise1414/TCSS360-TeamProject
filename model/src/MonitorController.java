import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps track of the drones, runs anomaly checks on them and saves
 * new anomalies to the database.
 */
public class MonitorController {
    private final Map<Integer, Drone> myDrones = new HashMap<>();
    private final AnomalyDetector myDetector = new AnomalyDetector();
    private final List<AnomalyRecord> myAnomalies = new ArrayList<>();
    private final AnomalyService myService;
    /** The running simulation, or null when it is stopped. */
    private TelemetryGenerator mySimulation;

    /**
     * Creates a controller with its own anomaly detector and a service
     * that saves anomalies to the SQLite database.
     */
    public MonitorController() {
        final DatabaseManager database = new DatabaseManager();
        database.initializeDatabase();
        myService = new AnomalyService(myDetector, new AnomalyRepository(database));
    }

    /**
     * Adds a drone, replacing any drone with the same ID.
     *
     * @param theDrone the drone to add, not null
     * @throws IllegalArgumentException if theDrone is null
     */
    public void addDrone(final Drone theDrone) {
        if (theDrone == null) {
            throw new IllegalArgumentException("Drone cannot be null.");
        }
        myDrones.put(theDrone.getDroneID(), theDrone);
    }

    /**
     * Returns the drone with the given ID, or null if there is none.
     *
     * @param theID the drone ID
     * @return the drone, or null
     */
    public Drone getDrone(final int theID) {
        return myDrones.get(theID);
    }

    /**
     * Returns how many drones are being monitored.
     * @return the number of drones
     */
    public int getDroneCount() {
        return myDrones.size();
    }

    /**
     * Every drone currently being monitored, in no particular order.
     *
     * @return a new list of the drones
     */
    public List<Drone> getDrones() {
        return new ArrayList<>(myDrones.values());
    }

    /**
     * The anomaly types active right now for each drone that has any.
     *
     * @return a new map of drone ID to its active anomaly types
     */
    public Map<Integer, Set<AnomalyType>> getActiveTypesByDrone() {
        return myDetector.getActiveTypesByDrone();
    }

    /**
     * Runs the anomaly checks on every drone and saves new anomalies to the database.
     *
     * @return the new anomalies found
     */
    public List<AnomalyRecord> update() {
        final List<AnomalyRecord> found =
                myService.processUpdate(new ArrayList<>(myDrones.values()));
        myAnomalies.addAll(found);
        return found;
    }

    /**
     * Every anomaly found so far, oldest first.
     *
     * @return a read-only view of the anomaly list
     */
    public List<AnomalyRecord> getAnomalies() {
        return Collections.unmodifiableList(myAnomalies);
    }

    /**
     * TCS-18: searches saved anomalies by type.
     *
     * @param theType the anomaly type to search for, not null
     * @return matching saved anomalies, newest first
     * @throws IllegalArgumentException if theType is null
     */
    public List<AnomalyRecord> searchByType(final AnomalyType theType) {
        if (theType == null) {
            throw new IllegalArgumentException("Type cannot be null.");
        }
        return myService.getByType(theType);
    }

    /**
     * TCS-26: every anomaly saved in the database, newest first.
     *
     * @return the saved anomaly history
     * @throws IllegalStateException if the database cannot be read
     */
    public List<AnomalyRecord> getHistory() {
        return myService.getHistory();
    }

    /**
     * TCS-28: saved anomalies between two times (both included), newest first.
     * The date search runs in the database.
     *
     * @param theStart the earliest time to include, not null
     * @param theEnd the latest time to include, not null
     * @return matching saved anomalies
     * @throws IllegalArgumentException if a time is null or theStart is after theEnd
     * @throws IllegalStateException if the database cannot be read
     */
    public List<AnomalyRecord> searchByDateRange(final Instant theStart, final Instant theEnd) {
        return myService.getByDateRange(theStart, theEnd);
    }

    /**
     * Exports the anomaly log, meaning every anomaly found since the program
     * started (the same records as the on-screen log), to a CSV file, oldest
     * first, replacing the file if it already exists. Older anomalies from
     * earlier runs stay in the database and can be found with the Anomaly Query
     * window. Ported from Hamsa Farah's Hamsa-Telemetry branch.
     *
     * @param theFilePath destination of the CSV file, not null
     * @return the number of anomaly records written
     * @throws IllegalArgumentException if theFilePath is null
     * @throws IllegalStateException if the file cannot be written
     */
    public int exportAnomalyLog(final Path theFilePath) {
        if (theFilePath == null) {
            throw new IllegalArgumentException("Export file path cannot be null.");
        }
        final List<AnomalyRecord> records = getAnomalies();
        try (BufferedWriter writer = Files.newBufferedWriter(theFilePath,
                StandardCharsets.UTF_8)) {
            writer.write(AnomalyRecord.CSV_HEADER);
            writer.newLine();
            for (final AnomalyRecord record : records) {
                writer.write(record.toCSVRow());
                writer.newLine();
            }
        } catch (final IOException e) {
            throw new IllegalStateException("Error exporting anomaly log: "
                    + e.getMessage(), e);
        }
        return records.size();
    }

    /**
     * Conditions that are happening right now.
     *
     * @return the active conditions
     */
    public Set<String> getActiveErrors() {
        return myDetector.getActiveConditions();
    }

    /**
     * Replaces the current drones with a new simulated fleet from
     * TelemetryGenerator. Call {@link #stepSimulation()} once per update
     * interval to move the drones.
     *
     * @return the number of simulated drones
     */
    public int startSimulation() {
        mySimulation = new TelemetryGenerator();
        // the new fleet reuses drone IDs, so forget the old drones' last readings
        myDetector.reset();
        myDrones.clear();
        for (final Drone drone : mySimulation.getDrones()) {
            addDrone(drone);
        }
        return myDrones.size();
    }

    /**
     * Moves the simulated drones forward by one update interval.
     * Does nothing if the simulation is not running.
     */
    public void stepSimulation() {
        if (mySimulation != null) {
            mySimulation.step();
        }
    }

    /**
     * Makes a simulated drone produce the given anomaly on the next update,
     * so each anomaly type can be demonstrated on demand.
     *
     * @param theDroneID the ID of a simulated drone
     * @param theType the anomaly to cause, not null
     * @throws IllegalStateException if the simulation is not running
     * @throws IllegalArgumentException if theType is null or the ID is unknown
     */
    public void forceAnomaly(final int theDroneID, final AnomalyType theType) {
        if (mySimulation == null) {
            throw new IllegalStateException("Start the simulation before forcing an anomaly.");
        }
        mySimulation.forceAnomaly(theDroneID, theType);
    }

    /**
     * Stops the simulation. The drones stay where they are on the map.
     */
    public void stopSimulation() {
        mySimulation = null;
    }

    /**
     * Tells whether the telemetry simulation is running.
     * @return true if the simulation is running
     */
    public boolean isSimulationRunning() {
        return mySimulation != null;
    }
}
