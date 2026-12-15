import java.awt.Toolkit;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/**
 * Plays audio alerts for certain anomalies
 * Crash warning - four fast high beeps - for a SUDDEN_ALTITUDE_DROP.</li>
 * Low battery alarm - two slower medium beeps - for LOW_BATTERY.</li>

 */
public class AudioAlert {


    enum Sound {
        NONE,
        /** Low battery alarm. */
        LOW_BATTERY,
        /** Crash warning (sudden altitude drop). */
        CRASH_WARNING
    }

    private static final float SAMPLE_RATE = 22_050f;
    private static final int BITS_PER_SAMPLE = 16;
    private static final int BYTES_PER_SAMPLE = 2;
    private static final int MS_PER_SECOND = 1000;
    private static final double VOLUME = 0.35;
    private static final int FADE_MS = 8;

    private static final double LOW_BATTERY_HZ = 660;
    private static final int LOW_BATTERY_BEEPS = 2;
    private static final int LOW_BATTERY_BEEP_MS = 220;
    private static final int LOW_BATTERY_GAP_MS = 140;

    private static final double CRASH_HZ = 1250;
    private static final int CRASH_BEEPS = 4;
    private static final int CRASH_BEEP_MS = 90;
    private static final int CRASH_GAP_MS = 60;

    /** Plays sounds one at a time off the GUI thread; daemon so it never blocks exit. */
    private final ExecutorService myPlayer = Executors.newSingleThreadExecutor(runnable -> {
        final Thread thread = new Thread(runnable, "audio-alert");
        thread.setDaemon(true);
        return thread;
    });

    /** True while a sound is playing. */
    private final AtomicBoolean myPlaying = new AtomicBoolean();

    private volatile boolean myEnabled = true;

    /**
     * Turns audio alerts on or off.
     *
     * @param theEnabled true to play alerts
     */
    public void setEnabled(final boolean theEnabled) {
        myEnabled = theEnabled;
    }

    /**
     * Tells whether sound alerts are turned on.
     * @return true if sound alerts will play
     */
    public boolean isEnabled() {
        return myEnabled;
    }

    /**
     * Plays the alert for the most serious of the given new anomalies, if any
     * needs one. Returns immediately; the sound plays in the background.
     *
     * @param theFound anomalies found in the latest update, not null
     * @throws IllegalArgumentException if theFound is null
     */
    public void alertFor(final List<AnomalyRecord> theFound) {
        if (theFound == null) {
            throw new IllegalArgumentException("Anomaly list cannot be null.");
        }
        final Sound sound = chooseSound(theFound);
        if (!myEnabled || sound == Sound.NONE || !myPlaying.compareAndSet(false, true)) {
            return;
        }
        myPlayer.execute(() -> {
            try {
                play(sound);
            } finally {
                myPlaying.set(false);
            }
        });
    }

    /**
     * Picks the alert for a set of anomalies: a crash warning wins over a low
     * battery alarm; other anomaly types have no sound.
     *
     * @param theFound anomalies found in one update, not null
     * @return the sound to play
     */
    static Sound chooseSound(final List<AnomalyRecord> theFound) {
        Sound result = Sound.NONE;
        for (final AnomalyRecord record : theFound) {
            if (AnomalyType.SUDDEN_ALTITUDE_DROP.name().equals(record.getType())) {
                return Sound.CRASH_WARNING;
            }
            if (AnomalyType.LOW_BATTERY.name().equals(record.getType())) {
                result = Sound.LOW_BATTERY;
            }
        }
        return result;
    }

    private static void play(final Sound theSound) {
        final byte[] samples = theSound == Sound.CRASH_WARNING
                ? beeps(CRASH_HZ, CRASH_BEEPS, CRASH_BEEP_MS, CRASH_GAP_MS)
                : beeps(LOW_BATTERY_HZ, LOW_BATTERY_BEEPS, LOW_BATTERY_BEEP_MS,
                        LOW_BATTERY_GAP_MS);
        final AudioFormat format =
                new AudioFormat(SAMPLE_RATE, BITS_PER_SAMPLE, 1, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
            line.open(format);
            line.start();
            line.write(samples, 0, samples.length);
            line.drain();
        } catch (final LineUnavailableException | IllegalArgumentException
                       | SecurityException e) {
            Toolkit.getDefaultToolkit().beep();
        }
    }

    // A run of identical sine-wave beeps separated by silence, as 16-bit mono samples.
    private static byte[] beeps(final double theHz, final int theCount,
                                final int theBeepMs, final int theGapMs) {
        final int beepSamples = samplesFor(theBeepMs);
        final int gapSamples = samplesFor(theGapMs);
        final int fadeSamples = samplesFor(FADE_MS);
        final byte[] data =
                new byte[theCount * (beepSamples + gapSamples) * BYTES_PER_SAMPLE];
        int index = 0;
        for (int beep = 0; beep < theCount; beep++) {
            for (int i = 0; i < beepSamples; i++) {
                final double fade = Math.min(1.0,
                        Math.min(i, beepSamples - 1 - i) / (double) fadeSamples);
                final short value = (short) (Math.sin(2 * Math.PI * theHz * i / SAMPLE_RATE)
                        * VOLUME * fade * Short.MAX_VALUE);
                data[index++] = (byte) value;
                data[index++] = (byte) (value >> Byte.SIZE);
            }
            index += gapSamples * BYTES_PER_SAMPLE; // silence is already zero
        }
        return data;
    }

    private static int samplesFor(final int theMs) {
        return (int) (SAMPLE_RATE * theMs / MS_PER_SECOND);
    }
}
