package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.InvalidInputException;
import java.nio.charset.StandardCharsets;

/** Rules for a new password. The upper limit is that of bcrypt: 72 bytes, 72 Latin or 36 Cyrillic letters. */
final class Passwords {

    static final String TOO_LONG = "Паролата е до 72 байта: 72 латински букви или 36 на кирилица.";

    private static final int MIN_LETTERS = 8;
    private static final int MAX_BYTES = 72;

    private Passwords() {
    }

    /**
     * Not an annotation on the field of the request, because Spring logs a rejected value at DEBUG level.
     */
    static void requireValidLength(String password) {
        if (password.isBlank() || password.length() < MIN_LETTERS) {
            throw new InvalidInputException("Паролата е поне 8 знака.");
        }
        if (!fitsBcrypt(password)) {
            throw new InvalidInputException(TOO_LONG);
        }
    }

    static boolean fitsBcrypt(String password) {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
