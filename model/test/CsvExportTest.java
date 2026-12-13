import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests for exporting the anomaly log to CSV (File > Save Anomaly Log to CSV).
 */
class CsvExportTest {

    private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");

    @Test
    void rowHasFieldsInHeaderOrder() {
        final AnomalyRecord record = new AnomalyRecord(5, 3, TIME, "LOW_BATTERY",
                "Battery at 14.2% (threshold 15%)");
        assertEquals("\"3\",\"2026-12-13T10:15:30Z\",\"LOW_BATTERY\","
                + "\"Battery at 14.2% (threshold 15%)\"", record.toCSVRow());
        assertEquals("DroneID,Timestamp,Type,Details", AnomalyRecord.CSV_HEADER);
    }

    @Test
    void commasAndQuotesInDetailsAreEscaped() {
        final AnomalyRecord record = new AnomalyRecord(0, 1, TIME, "SHARP_TURN",
                "Heading changed, \"fast\"");
        assertEquals("\"1\",\"2026-12-13T10:15:30Z\",\"SHARP_TURN\","
                + "\"Heading changed, \"\"fast\"\"\"", record.toCSVRow());
    }

    @Test
    void emptyDetailsGiveEmptyField() {
        final AnomalyRecord record = new AnomalyRecord(0, 2, TIME, "GPS_LOCATION_JUMP", "");
        assertEquals("\"2\",\"2026-12-13T10:15:30Z\",\"GPS_LOCATION_JUMP\",\"\"",
                record.toCSVRow());
    }

    @Test
    void exportWritesOnlyThisSessionsLog(@TempDir final Path theDir)
            throws IOException {
        // a new controller has found nothing yet, so older anomalies already
        // in the database must not be exported
        final MonitorController controller = new MonitorController();
        final Path file = theDir.resolve("log.csv");

        final int count = controller.exportAnomalyLog(file);

        assertEquals(0, count);
        assertEquals(List.of(AnomalyRecord.CSV_HEADER), Files.readAllLines(file));
    }

    @Test
    void exportRejectsNullPath() {
        assertThrows(IllegalArgumentException.class,
                () -> new MonitorController().exportAnomalyLog(null));
    }
}
