
package src;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles saving anomaly records and retrieving them from the database.
 * This repository acts as the connection between the application's
 * anomaly records and the database where those records are stored.
 */
public class AnomalyRepository {

    // Stores the DatabaseManager used to establish database connections.
    // Keeping this field private prevents other classes from directly
    // changing the database manager used by this repository.
    private final DatabaseManager myDatabaseManager;

    public AnomalyRepository(final DatabaseManager theDatabaseManager) {

        // A valid DatabaseManager is required because every database
        // operation in this class depends on it to establish a connection.
        if (theDatabaseManager == null) {
            throw new IllegalArgumentException(
                    "DatabaseManager cannot be null."
            );
        }

        myDatabaseManager = theDatabaseManager;
    }

    /**
     * Saves one anomaly record into the database.
     *
     * @param theRecord the anomaly record to save
     */
    public void save(final AnomalyRecord theRecord) {

        // Prevent saving a null record because there would be no
        // anomaly information available to insert into the database.
        if (theRecord == null) {
            throw new IllegalArgumentException(
                    "Anomaly record cannot be null."
            );
        }

        String sql = "INSERT INTO anomaly_records "
                + "(drone_id, timestamp, type, details) "
                + "VALUES (?, ?, ?, ?)";

        try (Connection connection = myDatabaseManager.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Drone IDs are stored as text to support IDs such as DRONE-01.
            statement.setString(1, theRecord.getDroneID());
            statement.setString(2, theRecord.getTimestamp().toString());
            statement.setString(3, theRecord.getType());
            statement.setString(4, theRecord.getDetails());

            // Execute the INSERT statement to save the anomaly record.
            statement.executeUpdate();

        } catch (SQLException theException) {

            // Convert the database exception into an unchecked exception
            // so the calling class is informed that saving failed.
            throw new IllegalStateException(
                    "Error saving anomaly record.", theException
            );
        }
    }

    /**
     * Gets every anomaly record, with the newest records first.
     *
     * @return all stored anomaly records
     */
    public List<AnomalyRecord> getAll() {
        return getByFilters(null, null, null, null);
    }

    /**
     * Gets all anomaly records for one specific drone.
     *
     * @param theDroneID the ID of the drone to search for
     * @return anomaly records belonging to the specified drone
     */
    public List<AnomalyRecord> getByDroneID(final String theDroneID) {

        if (theDroneID == null || theDroneID.isBlank()) {
            throw new IllegalArgumentException(
                    "Drone ID cannot be empty."
            );
        }

        return getByFilters(theDroneID, null, null, null);
    }

    /**
     * Gets all anomaly records that match a specific anomaly type.
     *
     * @param theType the anomaly type to search for
     * @return anomaly records matching the specified type
     */
    public List<AnomalyRecord> getByType(final String theType) {

        if (theType == null || theType.isBlank()) {
            throw new IllegalArgumentException(
                    "Anomaly type cannot be empty."
            );
        }

        return getByFilters(null, null, null, theType);
    }

    /**
     * Gets anomaly records between two timestamps.
     * Both the start and end timestamps are included in the search.
     *
     * @param theStart the beginning of the date range
     * @param theEnd the end of the date range
     * @return anomaly records within the specified date range
     */
    public List<AnomalyRecord> getByDateRange(
            final Instant theStart,
            final Instant theEnd) {

        if (theStart == null || theEnd == null) {
            throw new IllegalArgumentException(
                    "Start and end dates cannot be null."
            );
        }

        if (theStart.isAfter(theEnd)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date."
            );
        }

        return getByFilters(null, theStart, theEnd, null);
    }

    /**
     * Gets anomaly records matching any combination of supplied filters.
     * A null filter is ignored.
     *
     * @param theDroneID optional drone ID filter
     * @param theStart optional beginning of the date range
     * @param theEnd optional end of the date range
     * @param theType optional anomaly type filter
     * @return anomaly records matching all supplied filters
     */
    public List<AnomalyRecord> getByFilters(
            final String theDroneID,
            final Instant theStart,
            final Instant theEnd,
            final String theType) {

        if (theDroneID != null && theDroneID.isBlank()) {
            throw new IllegalArgumentException(
                    "Drone ID cannot be empty."
            );
        }

        if (theType != null && theType.isBlank()) {
            throw new IllegalArgumentException(
                    "Anomaly type cannot be empty."
            );
        }

        if ((theStart == null) != (theEnd == null)) {
            throw new IllegalArgumentException(
                    "Both start and end dates must be provided."
            );
        }

        if (theStart != null && theStart.isAfter(theEnd)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date."
            );
        }

        List<AnomalyRecord> records = new ArrayList<>();

        // Build the query using only the filters supplied by the caller.
        // Parameter placeholders keep user input separate from SQL.
        StringBuilder sql = new StringBuilder(
                "SELECT id, drone_id, timestamp, type, details "
                        + "FROM anomaly_records WHERE 1 = 1"
        );

        List<String> parameters = new ArrayList<>();

        if (theDroneID != null) {
            sql.append(" AND drone_id = ?");
            parameters.add(theDroneID);
        }

        if (theStart != null) {
            sql.append(" AND timestamp BETWEEN ? AND ?");
            parameters.add(theStart.toString());
            parameters.add(theEnd.toString());
        }

        if (theType != null) {
            sql.append(" AND type = ?");
            parameters.add(theType);
        }

        sql.append(" ORDER BY timestamp DESC");

        try (Connection connection = myDatabaseManager.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql.toString())) {

            // Assign each supplied filter to its matching SQL placeholder.
            for (int i = 0; i < parameters.size(); i++) {
                statement.setString(i + 1, parameters.get(i));
            }

            try (ResultSet results = statement.executeQuery()) {

                // Convert every matching database row into an object.
                while (results.next()) {
                    records.add(createRecord(results));
                }
            }

        } catch (SQLException theException) {

            throw new IllegalStateException(
                    "Error retrieving anomaly records.", theException
            );
        }

        return records;
    }

    /**
     * Converts one database result row into an AnomalyRecord object.
     *
     * @param theResults the result set positioned at the current database row
     * @return an AnomalyRecord containing the values from that row
     * @throws SQLException if a database value cannot be retrieved
     */
    private AnomalyRecord createRecord(final ResultSet theResults)
            throws SQLException {

        // Read each column from the current database row and pass its value
        // into the AnomalyRecord constructor. This keeps database retrieval
        // separate from object creation and avoids repeating conversion logic
        // throughout the repository's retrieval methods.
        return new AnomalyRecord(
                theResults.getInt("id"),
                theResults.getString("drone_id"),
                Instant.parse(theResults.getString("timestamp")),
                theResults.getString("type"),
                theResults.getString("details")
        );
    }
}
