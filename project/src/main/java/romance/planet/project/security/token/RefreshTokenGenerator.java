package romance.planet.project.security.token;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

public class RefreshTokenGenerator {
    private final SecureRandom random;

    public RefreshTokenGenerator(SecureRandom random) {
        this.random = Objects.requireNonNull(random, "Gerador seguro é obrigatório");
    }

    public String generate() {
        byte[] bytes = new byte[32];
        try {
            random.nextBytes(bytes);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } finally {
            Arrays.fill(bytes, (byte) 0);
        }
    }
}
