package romance.planet.project.security.service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import romance.planet.project.JwtTestSupport;
import romance.planet.project.config.JwtConfig;
import romance.planet.project.security.keys.JwtKeyLoader;
import romance.planet.project.config.JwtProperties;

import static org.assertj.core.api.Assertions.*;

class AccessTokenServiceTests {
    private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private JwtProperties properties;
    private AccessTokenService service;
    private NimbusJwtDecoder decoder;

    @BeforeEach
    void setup() {
        properties = JwtTestSupport.testProperties();
        service = new AccessTokenService(new JwtConfig().jwtEncoder(properties, new JwtKeyLoader().load(properties.publicKey(), properties.privateKey())), properties, CLOCK);
        decoder = signatureDecoder((RSAPublicKey) JwtTestSupport.testKeys().keyPair().getPublic());
    }

    @Test
    void signsWithRs256AndEmitsOnlyApprovedClaimsAndHeaders() {
        UUID userId = UUID.randomUUID();
        var result = service.issue(userId);
        Jwt jwt = decoder.decode(result.token());
        assertThat(jwt.getHeaders()).containsEntry("alg", "RS256")
                .containsEntry("typ", "JWT").containsEntry("kid", properties.keyId());
        assertThat(jwt.getClaims()).containsOnlyKeys("sub", "iss", "aud", "iat", "exp", "jti");
        assertThat(jwt.getSubject()).isEqualTo(userId.toString());
        assertThat(jwt.getClaimAsString("iss")).isEqualTo(properties.issuer());
        assertThat(jwt.getAudience()).isEqualTo(List.of(properties.audience()));
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThat(result.expiresAt()).isEqualTo(jwt.getExpiresAt());
        assertThat(UUID.fromString(jwt.getId()).toString()).isEqualTo(jwt.getId());
    }

    @Test
    void generatesDifferentIdentifiersOnRepeatedIssuance() {
        UUID id = UUID.randomUUID();
        Jwt first = decoder.decode(service.issue(id).token());
        Jwt second = decoder.decode(service.issue(id).token());
        assertThat(first.getId()).isNotEqualTo(second.getId());
        assertThat(first.getSubject()).isEqualTo(second.getSubject());
    }

    @Test
    void usesConfiguredLifetimeIssuerAudienceAndKeyId() {
        var configured = new JwtProperties("another-issuer", "another-api", "another-key",
                Duration.ofMinutes(3), properties.publicKey(), properties.privateKey(), properties.clockSkew());
        var issuer = new AccessTokenService(new JwtConfig().jwtEncoder(configured, new JwtKeyLoader().load(configured.publicKey(), configured.privateKey())), configured, CLOCK);
        var result = issuer.issue(UUID.randomUUID());
        Jwt jwt = decoder.decode(result.token());
        assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plus(configured.accessTokenTtl()));
        assertThat(result.expiresAt()).isEqualTo(jwt.getExpiresAt());
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("another-issuer");
        assertThat(jwt.getAudience()).containsExactly("another-api");
        assertThat(jwt.getHeaders()).containsEntry("kid", "another-key");
    }

    @Test
    void rejectsTamperedPayload() {
        String[] parts = service.issue(UUID.randomUUID()).token().split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String altered = payload.replace(properties.issuer(), "tampered-issuer");
        assertThat(altered).isNotEqualTo(payload);
        parts[1] = Base64.getUrlEncoder().withoutPadding().encodeToString(altered.getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> decoder.decode(String.join(".", parts))).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsSignatureWithDifferentPublicKey(@TempDir Path directory) throws Exception {
        var otherPair = JwtTestSupport.writeKeyPair(directory, 2048);
        var otherDecoder = signatureDecoder((RSAPublicKey) otherPair.keyPair().getPublic());
        String token = service.issue(UUID.randomUUID()).token();
        assertThatThrownBy(() -> otherDecoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void resultDoesNotExposeTokenInToString() {
        var result = service.issue(UUID.randomUUID());
        assertThat(result.toString()).doesNotContain(result.token());
        assertThat(result.toString()).isEqualTo("IssuedAccessToken[expiresAt=" + result.expiresAt() + "]");
    }

    @Test
    void requiresUserId() {
        assertThatNullPointerException().isThrownBy(() -> service.issue(null));
    }

    private NimbusJwtDecoder signatureDecoder(RSAPublicKey publicKey) {
        var verifier = NimbusJwtDecoder.withPublicKey(publicKey).signatureAlgorithm(SignatureAlgorithm.RS256).build();
        // Only tests use this decoder. Validate signatures; time claims are asserted with a fixed Clock.
        verifier.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
        return verifier;
    }
}
