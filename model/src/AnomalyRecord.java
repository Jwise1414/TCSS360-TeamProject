
package src;

import java.time.Instant;

/**
 * Represents one anomaly detected by the drone monitoring system.
 */
public class AnomalyRecord {

    private final int myAnomalyID;
    private final String myDroneID;
    private final Instant myTimestamp;
    private final String myType;
    private final String myDetails;

    /**
     * Creates an anomaly record.
     *
     * @param theAnomalyID unique database ID for the anomaly
     * @param theDroneID ID of the drone associated with the anomaly
     * @param theTimestamp time when the anomaly occurred
     * @param theType type of anomaly detected
     * @param theDetails description of the anomaly
     */
    public AnomalyRecord(
            final int theAnomalyID,
            final String theDroneID,
            final Instant theTimestamp,
            final String theType,
            final String theDetails) {

        if (theAnomalyID < 0) {
            throw new IllegalArgumentException(
                    "Anomaly ID cannot be negative."
            );
        }

        if (theDroneID == null || theDroneID.isBlank()) {
            throw new IllegalArgumentException(
                    "Drone ID cannot be empty."
            );
        }

        if (theTimestamp == null) {
            throw new IllegalArgumentException(
                    "Timestamp cannot be null."
            );
        }

        if (theType == null || theType.isBlank()) {
            throw new IllegalArgumentException(
                    "Anomaly type cannot be empty."
            );
        }

        if (theDetails == null || theDetails.isBlank()) {
            throw new IllegalArgumentException(
                    "Anomaly details cannot be empty."
            );
        }

        myAnomalyID = theAnomalyID;
        myDroneID = theDroneID;
        myTimestamp = theTimestamp;
        myType = theType;
        myDetails = theDetails;
    }

    public int getAnomalyID() {
        return myAnomalyID;
    }

    public String getDroneID() {
        return myDroneID;
    }

    public Instant getTimestamp() {
        return myTimestamp;
    }

    public String getType() {
        return myType;
    }

    public String getDetails() {
        return myDetails;
    }

    /**
     * Converts the anomaly record into a properly escaped CSV row.
     *
     * @return CSV-formatted anomaly record
     */
    public String toCSVRow() {
        return escapeCSV(myDroneID) + ","
                + escapeCSV(myTimestamp.toString()) + ","
                + escapeCSV(myType) + ","
                + escapeCSV(myDetails);
    }

    /**
     * Escapes a value so it can safely be written as a CSV field.
     *
     * @param theValue value to escape
     * @return escaped CSV field
     */
    private String escapeCSV(final String theValue) {
        return "\"" + theValue.replace("\"", "\"\"") + "\"";
    }
}
