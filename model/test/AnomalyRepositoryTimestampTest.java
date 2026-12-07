import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * Tests for the date search fix: timestamps must be stored in a fixed-length
 * format so the database's text comparison (BETWEEN / ORDER BY) matches
 * time order.
 *
 * @author Khalil Ahmednoor
 */
class AnomalyRepositoryTimestampTest {

    @Test
    void wholeSecondAndFractionHaveSameLength() {
        final String whole = AnomalyRepository.formatTimestamp(
                Instant.parse("2026-11-20T10:00:00Z"));
        final String fraction = AnomalyRepository.formatTimestamp(
                Instant.parse("2026-11-20T10:00:00.5Z"));
        assertEquals(whole.length(), fraction.length());
    }

    @Test
    void textOrderMatchesTimeOrderWithinOneSecond() {
        // Instant.toString() gives "10:00:00Z" and "10:00:00.5Z", which sort
        // the wrong way as text. The stored format must sort them correctly.
        final String earlier = AnomalyRepository.formatTimestamp(
                Instant.parse("2026-11-20T10:00:00Z"));
        final String later = AnomalyRepository.formatTimestamp(
                Instant.parse("2026-11-20T10:00:00.5Z"));
        assertTrue(earlier.compareTo(later) < 0);
    }

    @Test
    void recordInsideRangeIsBetweenTheBounds() {
        final String start = AnomalyRepository.formatTimestamp(
                Instant.parse("2026-11-20T10:00:00Z"));
        final String record = AnomalyRepository.formatTimestamp(
                Instant.parse("2026-11-20T10:00:00.250Z"));
        final String end = AnomalyRepository.formatTimestamp(
                Instant.parse("2026-11-20T10:00:01Z"));
        assertTrue(start.compareTo(record) <= 0 && record.compareTo(end) <= 0);
    }

    @Test
    void storedTextParsesBackToSameInstant() {
        final Instant time = Instant.parse("2026-12-06T22:45:12.123456789Z");
        assertEquals(time, Instant.parse(AnomalyRepository.formatTimestamp(time)));
    }
}
