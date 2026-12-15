import java.time.Instant;

/**
 * A single anomaly found for a drone at a point in time.
 */
public class AnomalyRecord {
    /** Smallest allowed anomaly ID (0 means not saved yet). */
    private static final int MIN_ANOMALY_ID = 0;

    /** Smallest allowed drone ID. */
    private static final int MIN_DRONE_ID = 0;

    /** Column headings for a CSV file of anomaly records (see {@link #toCSVRow()}). */
    public static final String CSV_HEADER = "DroneID,Timestamp,Type,Details";

    private final int myAnomalyID;
    private final int myDroneID;
    private final Instant myTimestamp;
    private final String myType;
    private final String myDetails;

    /**
     * Creates an anomaly record.
     *
     * @param theAnomalyID the anomaly ID, 0 or greater
     * @param theDroneID the ID of the drone, 0 or greater
     * @param theTimestamp when the anomaly happened, not null
     * @param theType the anomaly type name, not null or blank
     * @param theDetails a description of the anomaly, not null
     * @throws IllegalArgumentException if any argument is invalid
     */
    public AnomalyRecord(final int theAnomalyID, final int theDroneID,
                         final Instant theTimestamp, final String theType,
                         final String theDetails) {
        if (theAnomalyID < MIN_ANOMALY_ID) {
            throw new IllegalArgumentException("Anomaly ID cannot be negative: " + theAnomalyID);
        }
        if (theDroneID < MIN_DRONE_ID) {
            throw new IllegalArgumentException("Drone ID cannot be negative: " + theDroneID);
        }
        if (theTimestamp == null) {
            throw new IllegalArgumentException("Timestamp cannot be null.");
        }
        if (theType == null || theType.isBlank()) {
            throw new IllegalArgumentException("Type cannot be null or blank.");
        }
        if (theDetails == null) {
            throw new IllegalArgumentException("Details cannot be null.");
        }
        myAnomalyID = theAnomalyID;
        myDroneID = theDroneID;
        myTimestamp = theTimestamp;
        myType = theType;
        myDetails = theDetails;
    }

    /**
     * Returns the database ID of this anomaly.
     * @return the anomaly ID
     */
    public int getAnomalyID() {
        return myAnomalyID;
    }

    /**
     * Returns the ID of the drone that had this anomaly.
     * @return the drone ID
     */
    public int getDroneID() {
        return myDroneID;
    }

    /**
     * Returns when the anomaly was detected.
     * @return the detection time (UTC)
     */
    public Instant getTimestamp() {
        return myTimestamp;
    }

    /**
     * Returns the anomaly type name, such as LOW_BATTERY.
     * @return the anomaly type
     */
    public String getType() {
        return myType;
    }

    /**
     * Returns the description of the anomaly and its telemetry values.
     * @return the anomaly details
     */
    public String getDetails() {
        return myDetails;
    }

    /**
     * Converts the anomaly record into a properly escaped CSV row, in the
     * order of {@link #CSV_HEADER}. Ported from Hamsa Farah's Hamsa-Telemetry branch.
     *
     * @return CSV-formatted anomaly record
     */
    public String toCSVRow() {
        return escapeCSV(String.valueOf(myDroneID)) + ","
                + escapeCSV(myTimestamp.toString()) + ","
                + escapeCSV(myType) + ","
                + escapeCSV(myDetails);
    }

    /**
     * Escapes a value so it can safely be written as a CSV field: wraps it in
     * quotes and doubles any quotes inside it, so commas and quotes in the
     * details do not break the row.
     *
     * @param theValue value to escape
     * @return escaped CSV field
     */
    private static String escapeCSV(final String theValue) {
        return "\"" + theValue.replace("\"", "\"\"") + "\"";
    }
}
