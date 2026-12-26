package bg.tues.vulntrack.common;

/** The request breaks a rule that annotations on the DTO cannot express. */
public class InvalidInputException extends VulnTrackException {

    public InvalidInputException(String message) {
        super(message);
    }
}
