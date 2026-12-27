package bg.tues.vulntrack.common;

/** Cleans up text from a request before it is checked and saved. */
public final class Texts {

    private Texts() {
    }

    /** Without the spaces around it, so that "srv " is the same name as "srv". */
    public static String strip(String text) {
        return text == null ? null : text.strip();
    }

    /** The same, but an empty field of a form becomes a missing value. */
    public static String stripToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
