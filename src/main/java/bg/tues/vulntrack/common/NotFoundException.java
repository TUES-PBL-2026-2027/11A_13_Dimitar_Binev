package bg.tues.vulntrack.common;

/** The requested object does not exist. */
public class NotFoundException extends VulnTrackException {

    public NotFoundException(String message) {
        super(message);
    }
}
