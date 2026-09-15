package romance.planet.project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.util.Base64;
import org.springframework.core.io.FileSystemResource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import romance.planet.project.config.JwtProperties;

public abstract class JwtTestSupport {
    private static final PemKeyPair KEYS = temporaryKeys();

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("security.jwt.issuer", () -> "romance-planet-test");
        registry.add("security.jwt.audience", () -> "romance-planet-test-api");
        registry.add("security.jwt.key-id", () -> "test-key");
        registry.add("security.jwt.clock-skew", () -> "30s");
        registry.add("security.jwt.access-token-ttl", () -> "15m");
        registry.add("security.jwt.public-key", () -> KEYS.publicKey().toUri().toString());
        registry.add("security.jwt.private-key", () -> KEYS.privateKey().toUri().toString());
    }

    public static PemKeyPair testKeys() {
        return KEYS;
    }

    public static JwtProperties testProperties() {
        return new JwtProperties("romance-planet-test", "romance-planet-test-api", "test-key",
                Duration.ofMinutes(15), new FileSystemResource(KEYS.publicKey()),
                new FileSystemResource(KEYS.privateKey()), Duration.ofSeconds(30));
    }

    public static PemKeyPair writeKeyPair(Path directory, int bits) throws GeneralSecurityException, IOException {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        KeyPair pair = generator.generateKeyPair();
        Path publicKey = directory.resolve("public.pem");
        Path privateKey = directory.resolve("private.pem");
        Files.writeString(publicKey, pem("PUBLIC KEY", pair.getPublic().getEncoded()), StandardCharsets.US_ASCII);
        Files.writeString(privateKey, pem("PRIVATE KEY", pair.getPrivate().getEncoded()), StandardCharsets.US_ASCII);
        if (Files.getFileStore(privateKey).supportsFileAttributeView("posix")) {
            Files.setPosixFilePermissions(privateKey, java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
        }
        return new PemKeyPair(publicKey, privateKey, pair);
    }

    private static PemKeyPair temporaryKeys() {
        try {
            Path directory = Files.createTempDirectory("romance-jwt-test-");
            directory.toFile().deleteOnExit();
            PemKeyPair keys = writeKeyPair(directory, 2048);
            keys.publicKey().toFile().deleteOnExit();
            keys.privateKey().toFile().deleteOnExit();
            return keys;
        } catch (IOException | GeneralSecurityException exception) {
            throw new IllegalStateException("Não foi possível preparar as chaves JWT temporárias dos testes");
        }
    }

    private static String pem(String label, byte[] encoded) {
        return "-----BEGIN " + label + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(encoded)
                + "\n-----END " + label + "-----\n";
    }

    public record PemKeyPair(Path publicKey, Path privateKey, KeyPair keyPair) { }
}
