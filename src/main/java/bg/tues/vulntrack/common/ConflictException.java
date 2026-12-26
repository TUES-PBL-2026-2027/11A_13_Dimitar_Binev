package bg.tues.vulntrack.common;

/** The operation contradicts the current state of the data. */
public class ConflictException extends VulnTrackException {

    public ConflictException(String message) {
        super(message);
    }
}
