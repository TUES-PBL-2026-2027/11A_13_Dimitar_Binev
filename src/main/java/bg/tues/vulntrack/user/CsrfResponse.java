package bg.tues.vulntrack.user;

/** The token, and the header in which each changing request must send it. */
public record CsrfResponse(String headerName, String token) {
}
