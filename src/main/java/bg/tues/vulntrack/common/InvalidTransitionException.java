package bg.tues.vulntrack.common;

/** The task cannot move from its current status to the requested one. */
public class InvalidTransitionException extends ConflictException {

    public InvalidTransitionException(String message) {
        super(message);
    }
}
