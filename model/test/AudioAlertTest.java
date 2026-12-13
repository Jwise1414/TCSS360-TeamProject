import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests which audio alert is chosen for a set of new anomalies.
 * (The sound itself is not played in these tests.)
 */
class AudioAlertTest {

    private static AnomalyRecord record(final AnomalyType theType) {
        return new AnomalyRecord(0, 1, Instant.parse("2026-12-13T10:00:00Z"),
                theType.name(), "test");
    }

    @Test
    void noAnomaliesMeansNoSound() {
        assertEquals(AudioAlert.Sound.NONE, AudioAlert.chooseSound(List.of()));
    }

    @Test
    void lowBatteryPlaysBatteryAlarm() {
        assertEquals(AudioAlert.Sound.LOW_BATTERY,
                AudioAlert.chooseSound(List.of(record(AnomalyType.LOW_BATTERY))));
    }

    @Test
    void altitudeDropPlaysCrashWarning() {
        assertEquals(AudioAlert.Sound.CRASH_WARNING,
                AudioAlert.chooseSound(List.of(record(AnomalyType.SUDDEN_ALTITUDE_DROP))));
    }

    @Test
    void crashWarningWinsOverLowBattery() {
        assertEquals(AudioAlert.Sound.CRASH_WARNING, AudioAlert.chooseSound(List.of(
                record(AnomalyType.LOW_BATTERY),
                record(AnomalyType.SUDDEN_ALTITUDE_DROP))));
    }

    @Test
    void turnsAndGpsJumpsHaveNoSound() {
        assertEquals(AudioAlert.Sound.NONE, AudioAlert.chooseSound(List.of(
                record(AnomalyType.SHARP_TURN),
                record(AnomalyType.GPS_LOCATION_JUMP))));
    }

    @Test
    void canBeMuted() {
        final AudioAlert alert = new AudioAlert();
        alert.setEnabled(false);
        assertFalse(alert.isEnabled());
        // muted, so this returns without playing anything
        alert.alertFor(List.of(record(AnomalyType.LOW_BATTERY)));
    }

    @Test
    void rejectsNullList() {
        assertThrows(IllegalArgumentException.class, () -> new AudioAlert().alertFor(null));
    }
}
