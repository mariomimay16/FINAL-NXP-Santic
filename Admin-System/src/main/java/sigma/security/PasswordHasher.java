package sigma.security;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** PBKDF2-HMAC-SHA256 with a per-password random salt (JDK only). Stored form: iterations$salt$hash. */
public final class PasswordHasher {
    private static final int ITER = 210_000, KEY_BITS = 256;
    private PasswordHasher() {}

    public static String hash(char[] password) {
        byte[] salt = new byte[16]; new SecureRandom().nextBytes(salt);
        return ITER + "$" + Base64.getEncoder().encodeToString(salt) + "$" + Base64.getEncoder().encodeToString(derive(password, salt, ITER));
    }
    public static boolean verify(char[] password, String stored) {
        String[] p = stored.split("\\$");
        if (p.length != 3) return false;
        byte[] expected = Base64.getDecoder().decode(p[2]);
        return MessageDigest.isEqual(expected, derive(password, Base64.getDecoder().decode(p[1]), Integer.parseInt(p[0])));
    }
    private static byte[] derive(char[] pw, byte[] salt, int iter) {
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(pw, salt, iter, KEY_BITS)).getEncoded(); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    /** Change-password rule set: both fields required and equal. No minimum length is defined by the design, so none is enforced. */
    public static java.util.Optional<String> validateNewPassword(String pw, String confirm) {
        if (pw == null || pw.isBlank()) return java.util.Optional.of("A new password is required.");
        if (!pw.equals(confirm)) return java.util.Optional.of("The new password and its confirmation do not match.");
        return java.util.Optional.empty();
    }
}
