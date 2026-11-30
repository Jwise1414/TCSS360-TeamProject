
package test;

import src.DatabaseManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

public class DatabaseManagerTest {

    public static void main(String[] args) throws Exception {

        Path testDirectory =
                Files.createTempDirectory("drone-database-test");

        Path databaseFile = testDirectory.resolve("test.db");

        String databaseUrl =
                "jdbc:sqlite:" + databaseFile.toAbsolutePath();

        DatabaseManager databaseManager =
                new DatabaseManager(databaseUrl);

        try {
            // Initialize the temporary database.
            databaseManager.initializeDatabase();

            // Check that the anomaly table exists.
            try (Connection connection =
                         databaseManager.getConnection();
                 Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(
                         "SELECT name FROM sqlite_master "
                                 + "WHERE type = 'table' "
                                 + "AND name = 'anomaly_records'")) {

                if (!results.next()) {
                    throw new AssertionError(
                            "Anomaly table was not created."
                    );
                }
            }

            // Check that the anomaly table contains the required columns.
            Set<String> columns = new HashSet<>();

            try (Connection connection =
                         databaseManager.getConnection();
                 Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(
                         "PRAGMA table_info(anomaly_records)")) {

                while (results.next()) {
                    columns.add(results.getString("name"));
                }
            }

            if (!columns.contains("drone_id")
                    || !columns.contains("timestamp")
                    || !columns.contains("type")
                    || !columns.contains("details")) {
                throw new AssertionError(
                        "Anomaly table is missing required columns."
                );
            }

            System.out.println(
                    "DatabaseManagerTest passed!"
            );

        } finally {
            Files.deleteIfExists(databaseFile);
            Files.deleteIfExists(testDirectory);
        }
    }
}
