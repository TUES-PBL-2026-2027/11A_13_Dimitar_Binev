package bg.tues.vulntrack.common;

/** The current user may not perform this operation on this object. */
public class ForbiddenException extends VulnTrackException {

    public ForbiddenException(String message) {
        super(message);
    }
}
