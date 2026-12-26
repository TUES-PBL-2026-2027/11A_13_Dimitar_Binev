package bg.tues.vulntrack.user;

import java.nio.charset.StandardCharsets;

/** The limit of bcrypt: 72 bytes, which is 72 Latin or 36 Cyrillic letters. */
final class Passwords {

    static final String TOO_LONG = "Паролата е до 72 байта: 72 латински букви или 36 на кирилица.";

    private static final int MAX_BYTES = 72;

    private Passwords() {
    }

    static boolean fitsBcrypt(String password) {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
