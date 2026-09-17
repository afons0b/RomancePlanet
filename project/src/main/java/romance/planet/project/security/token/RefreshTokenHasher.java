package romance.planet.project.security.token;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Objects;

public class RefreshTokenHasher {
    public byte[] hash(String token) {
        Objects.requireNonNull(token, "Refresh token é obrigatório");
        byte[] bytes = token.getBytes(StandardCharsets.UTF_8);
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 indisponível");
        } finally {
            Arrays.fill(bytes, (byte) 0);
        }
    }
}
