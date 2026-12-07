
package src;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Handles connecting to the SQLite database and preparing it for use.
 */
public class DatabaseManager {

    private static final String DEFAULT_DATABASE_URL =
            "jdbc:sqlite:data/drone-monitor.db";

    private static final String JDBC_PREFIX = "jdbc:sqlite:";

    private final String myDatabaseUrl;

    /**
     * Creates a manager using the application's default database.
     */
    public DatabaseManager() {
        this(DEFAULT_DATABASE_URL);
    }

    /**
     * Creates a manager using the supplied database URL.
     *
     * @param theDatabaseUrl the SQLite database connection URL
     */
    public DatabaseManager(final String theDatabaseUrl) {

        if (theDatabaseUrl == null || theDatabaseUrl.isBlank()
                || !theDatabaseUrl.startsWith(JDBC_PREFIX)) {
            throw new IllegalArgumentException(
                    "A valid SQLite database URL is required."
            );
        }

        myDatabaseUrl = theDatabaseUrl;
    }

    /**
     * Opens a connection to the database.
     *
     * @return an active database connection
     * @throws SQLException if the connection cannot be established
     */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(myDatabaseUrl);
    }

    /**
     * Creates the database directory and anomaly table if necessary.
     */
    public void initializeDatabase() {

        // Create the parent directory when using a file-based database.
        String databasePath = myDatabaseUrl.substring(JDBC_PREFIX.length());

        // Remove optional SQLite connection parameters from the file path.
        int queryIndex = databasePath.indexOf('?');

        if (queryIndex >= 0) {
            databasePath = databasePath.substring(0, queryIndex);
        }

        // In-memory databases do not require a directory.
        if (!databasePath.equals(":memory:")
                && !databasePath.startsWith("file:")) {

            File databaseFile = new File(databasePath);
            File parentDirectory = databaseFile.getParentFile();

            if (parentDirectory != null
                    && !parentDirectory.exists()
                    && !parentDirectory.mkdirs()) {
                throw new IllegalStateException(
                        "Could not create the database directory."
                );
            }

            if (parentDirectory != null && !parentDirectory.isDirectory()) {
                throw new IllegalStateException(
                        "The database path is not a directory."
                );
            }
        }

        String createTableSQL =
                "CREATE TABLE IF NOT EXISTS anomaly_records ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "drone_id TEXT NOT NULL, "
                        + "timestamp TEXT NOT NULL, "
                        + "type TEXT NOT NULL, "
                        + "details TEXT NOT NULL"
                        + ")";

        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {

            statement.execute(createTableSQL);

            // Update an existing table if it uses the older schema.
            migrateAnomalyTable(connection);

            System.out.println("Database initialized successfully.");

        } catch (SQLException theException) {
            throw new IllegalStateException(
                    "Database initialization failed.", theException
            );
        }
    }

    /**
     * Updates the anomaly table when its schema does not match the SRS.
     *
     * @param theConnection active database connection
     * @throws SQLException if the migration cannot be completed
     */
    private void migrateAnomalyTable(final Connection theConnection)
            throws SQLException {

        boolean needsMigration = false;

        // Check the existing column definitions.
        try (Statement statement = theConnection.createStatement();
             ResultSet resultSet =
                     statement.executeQuery("PRAGMA table_info(anomaly_records)")) {

            while (resultSet.next()) {

                String columnName = resultSet.getString("name");
                String columnType = resultSet.getString("type");
                boolean notNull = resultSet.getInt("notnull") == 1;

                if ("drone_id".equals(columnName)
                        && !"TEXT".equalsIgnoreCase(columnType)) {
                    needsMigration = true;
                }

                if ("details".equals(columnName) && !notNull) {
                    needsMigration = true;
                }
            }
        }

        if (!needsMigration) {
            return;
        }

        // Preserve existing records while updating the table structure.
        boolean originalAutoCommit = theConnection.getAutoCommit();

        try {
            theConnection.setAutoCommit(false);

            try (Statement statement = theConnection.createStatement()) {

                statement.execute(
                        "CREATE TABLE anomaly_records_new ("
                                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                                + "drone_id TEXT NOT NULL, "
                                + "timestamp TEXT NOT NULL, "
                                + "type TEXT NOT NULL, "
                                + "details TEXT NOT NULL"
                                + ")"
                );

                statement.execute(
                        "INSERT INTO anomaly_records_new "
                                + "(id, drone_id, timestamp, type, details) "
                                + "SELECT id, CAST(drone_id AS TEXT), "
                                + "timestamp, type, COALESCE(details, '') "
                                + "FROM anomaly_records"
                );

                statement.execute("DROP TABLE anomaly_records");

                statement.execute(
                        "ALTER TABLE anomaly_records_new "
                                + "RENAME TO anomaly_records"
                );
            }

            theConnection.commit();

        } catch (SQLException theException) {

            theConnection.rollback();
            throw theException;

        } finally {
            theConnection.setAutoCommit(originalAutoCommit);
        }
    }
}
