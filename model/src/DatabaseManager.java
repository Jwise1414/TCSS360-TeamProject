package src;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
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

        String createTableSQL =
                "CREATE TABLE IF NOT EXISTS anomaly_records ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "drone_id INTEGER NOT NULL, "
                        + "timestamp TEXT NOT NULL, "
                        + "type TEXT NOT NULL, "
                        + "details TEXT"
                        + ")";

        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {

            statement.execute(createTableSQL);

            System.out.println("Database initialized successfully.");

        } catch (SQLException theException) {
            throw new IllegalStateException(
                    "Database initialization failed.", theException
            );
        }
    }
}