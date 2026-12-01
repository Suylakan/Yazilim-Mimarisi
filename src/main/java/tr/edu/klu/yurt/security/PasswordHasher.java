package tr.edu.klu.yurt.security;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

/**
 * Şifreleri PBKDF2WithHmacSHA256 ile özetler (JDK'da yerleşik, ek kütüphane gerekmez).
 *
 * <p>Her şifre için rastgele bir tuz üretilir; aynı şifreye sahip iki kullanıcının özetleri
 * farklı olur. Veritabanında şifrenin kendisi değil yalnızca özet ve tuz saklanır.
 */
public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int SALT_BYTES = 16;

    private final SecureRandom random = new SecureRandom();

    /** Şifre için yeni bir tuz üretir ve özetini hesaplar. */
    public HashedPassword hash(String password) {
        Objects.requireNonNull(password, "password");
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        byte[] hash = pbkdf2(password, salt);
        Base64.Encoder encoder = Base64.getEncoder();
        return new HashedPassword(encoder.encodeToString(hash), encoder.encodeToString(salt));
    }

    /** Girilen şifrenin saklanan özetle eşleşip eşleşmediğini sabit sürede karşılaştırır. */
    public boolean verify(String password, String storedHash, String storedSalt) {
        if (password == null || storedHash == null || storedSalt == null) {
            return false;
        }
        Base64.Decoder decoder = Base64.getDecoder();
        byte[] expected;
        byte[] salt;
        try {
            expected = decoder.decode(storedHash);
            salt = decoder.decode(storedSalt);
        } catch (IllegalArgumentException malformed) {
            return false;
        }
        byte[] actual = pbkdf2(password, salt);
        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] pbkdf2(String password, byte[] salt) {
        char[] chars = password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(ALGORITHM + " algoritması kullanılamıyor.", e);
        } finally {
            spec.clearPassword();
            Arrays.fill(chars, '\0');
        }
    }
}
