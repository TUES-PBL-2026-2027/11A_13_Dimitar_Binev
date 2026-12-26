package bg.tues.vulntrack.common;

/**
 * Parent of all errors raised by the business logic. The message is shown to the user.
 * It carries no HTTP status: only {@link GlobalExceptionHandler} knows about HTTP.
 */
public abstract class VulnTrackException extends RuntimeException {

    protected VulnTrackException(String message) {
        super(message);
    }
}
