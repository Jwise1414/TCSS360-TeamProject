
package test;



import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

public class AnomalyRepositoryTest {

    public static void main(String[] args) throws Exception {

        Path testDirectory =
                Files.createTempDirectory("drone-repository-test");

        Path databaseFile = testDirectory.resolve("test.db");

        String databaseUrl =
                "jdbc:sqlite:" + databaseFile.toAbsolutePath();

        DatabaseManager databaseManager =
                new DatabaseManager(databaseUrl);

        try {
            // Initialize the temporary database.
            databaseManager.initializeDatabase();

            // Create the repository using the test database.
            AnomalyRepository repository =
                    new AnomalyRepository(databaseManager);

            // Check that an empty database returns no records.
            if (!repository.getAll().isEmpty()) {
                throw new AssertionError(
                        "Expected an empty database."
                );
            }

            // Create a sample anomaly.
            Instant timestamp =
                    Instant.parse("2026-11-22T10:00:00Z");

            AnomalyRecord anomaly = new AnomalyRecord(
                    0,
                    101,
                    timestamp,
                    "LOW_BATTERY",
                    "Drone battery level is low."
            );

            // Save the anomaly.
            repository.save(anomaly);

            // Create and save a second anomaly.
            Instant secondTimestamp =
                    Instant.parse("2026-11-23T10:00:00Z");

            AnomalyRecord secondAnomaly = new AnomalyRecord(
                    0,
                    202,
                    secondTimestamp,
                    "SHARP_TURN",
                    "Drone made a sharp turn."
            );

            repository.save(secondAnomaly);

            // Retrieve all saved anomalies.
            List<AnomalyRecord> records = repository.getAll();

            // Confirm that both anomalies were saved.
            if (records.size() != 2) {
                throw new AssertionError(
                        "Expected two anomalies but found "
                                + records.size()
                );
            }

            // Check that the saved information matches.
            AnomalyRecord savedRecord = records.get(1);

            if (savedRecord.getDroneID() != 101) {
                throw new AssertionError("Drone ID does not match.");
            }

            if (!savedRecord.getType().equals("LOW_BATTERY")) {
                throw new AssertionError("Anomaly type does not match.");
            }

            if (!savedRecord.getDetails().equals(
                    "Drone battery level is low.")) {
                throw new AssertionError("Anomaly details do not match.");
            }

            if (!savedRecord.getTimestamp().equals(timestamp)) {
                throw new AssertionError("Timestamp does not match.");
            }

            // Check the repository's drone ID filtering method.
            List<AnomalyRecord> droneRecords =
                    repository.getByDroneID(101);

            if (droneRecords.size() != 1) {
                throw new AssertionError(
                        "Drone ID filtering did not return the expected record."
                );
            }

            // Check that querying a nonexistent drone returns no records.
            List<AnomalyRecord> nonexistentDroneRecords =
                    repository.getByDroneID(999);

            if (!nonexistentDroneRecords.isEmpty()) {
                throw new AssertionError(
                        "Expected no records for a nonexistent drone."
                );
            }

            // Check filtering by anomaly type.
            List<AnomalyRecord> typeRecords =
                    repository.getByType("LOW_BATTERY");

            if (typeRecords.size() != 1
                    || !typeRecords.get(0).getType().equals("LOW_BATTERY")) {
                throw new AssertionError(
                        "Anomaly type filtering failed."
                );
            }

            // Check filtering by date range.
            List<AnomalyRecord> dateRecords =
                    repository.getByDateRange(timestamp, timestamp);

            if (dateRecords.size() != 1
                    || !dateRecords.get(0).getTimestamp().equals(timestamp)) {
                throw new AssertionError(
                        "Date range filtering failed."
                );
            }

            System.out.println(
                    "AnomalyRepositoryTest passed!"
            );

        } finally {
            Files.deleteIfExists(databaseFile);
            Files.deleteIfExists(testDirectory);
        }
    }
}
