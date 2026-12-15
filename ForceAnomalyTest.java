import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Tests for TelemetryGenerator.forceAnomaly, which lets the demo show
 * each anomaly type on demand. A seeded Random keeps every run the same.
 *
 * @author Khalil Ahmednoor
 */
class ForceAnomalyTest {

    private static final int DRONE_ID = 1;

    @ParameterizedTest
    @EnumSource(AnomalyType.class)
    void forcedAnomalyIsDetectedOnNextUpdate(final AnomalyType theType) {
        final TelemetryGenerator generator = new TelemetryGenerator(new Random(0));
        final AnomalyDetector detector = new AnomalyDetector();

        // two normal updates so the detector has a previous state to compare against
        checkAll(generator, detector);
        generator.step();
        checkAll(generator, detector);

        generator.forceAnomaly(DRONE_ID, theType);
        generator.step();

        boolean found = false;
        for (final Drone drone : generator.getDrones()) {
            for (final AnomalyRecord record : detector.check(drone)) {
                if (drone.getDroneID() == DRONE_ID && record.getType().equals(theType.name())) {
                    found = true;
                }
            }
        }
        assertTrue(found, theType + " should be detected after it is forced");
    }

    @Test
    void unknownDroneIDThrows() {
        final TelemetryGenerator generator = new TelemetryGenerator(new Random(0));
        assertThrows(IllegalArgumentException.class,
                () -> generator.forceAnomaly(99, AnomalyType.SHARP_TURN));
    }

    @Test
    void nullTypeThrows() {
        final TelemetryGenerator generator = new TelemetryGenerator(new Random(0));
        assertThrows(IllegalArgumentException.class,
                () -> generator.forceAnomaly(DRONE_ID, null));
    }

    private static void checkAll(final TelemetryGenerator theGenerator,
                                 final AnomalyDetector theDetector) {
        final List<Drone> drones = theGenerator.getDrones();
        for (final Drone drone : drones) {
            theDetector.check(drone);
        }
    }
}
