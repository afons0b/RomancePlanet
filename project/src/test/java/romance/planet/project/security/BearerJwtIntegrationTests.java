package romance.planet.project.security;

import jakarta.persistence.EntityManagerFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import romance.planet.project.JwtTestSupport;
import romance.planet.project.PostgresTestSupport;
import romance.planet.project.config.JwtProperties;
import romance.planet.project.security.service.AccessTokenService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import({BearerJwtIntegrationTests.TestClockConfig.class, BearerJwtIntegrationTests.ProtectedController.class})
class BearerJwtIntegrationTests extends PostgresTestSupport {
    private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");
    private static final String ROUTE = "/bearer-test/protected";
    private static final String UNAUTHORIZED = """
            {"status":401,"title":"Unauthorized","detail":"Autenticação necessária"}
            """;
    @Autowired WebApplicationContext context;
    @Autowired JwtEncoder encoder;
    @Autowired JwtProperties properties;
    @Autowired AccessTokenService tokens;
    @Autowired EntityManagerFactory entityManagerFactory;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .alwaysExpect(result -> assertThat(result.getRequest().getSession(false)).isNull())
                .alwaysExpect(header().doesNotExist(HttpHeaders.SET_COOKIE)).build();
    }

    @Test
    void validTokenExposesSubjectAndBearerFactorWithoutScopesOrDatabaseLookup() throws Exception {
        UUID id = UUID.randomUUID();
        String token = tokens.issue(id).token();
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        boolean previouslyEnabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            request(token).andExpect(status().isOk())
                    .andExpect(jsonPath("$.subject").value(id.toString()))
                    .andExpect(jsonPath("$.authorities", hasItem("FACTOR_BEARER")))
                    .andExpect(jsonPath("$.authorities", not(hasItem(startsWith("SCOPE_")))));
            assertThat(statistics.getPrepareStatementCount()).isZero();
        } finally {
            statistics.setStatisticsEnabled(previouslyEnabled);
        }
        // Authentication must not survive without a token on the next request.
        unauthorized(mvc.perform(get(ROUTE)));
    }

    @Test
    void absentTokenReturnsGenericUnauthorized() throws Exception {
        unauthorized(mvc.perform(get(ROUTE)));
    }

    @Test
    void tamperedTokenReturnsGenericUnauthorized() throws Exception {
        String token = signed(builder -> { });
        String[] parts = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        parts[1] = Base64.getUrlEncoder().withoutPadding().encodeToString(
                payload.replace(properties.issuer(), "tampered-issuer").getBytes(StandardCharsets.UTF_8));
        unauthorized(request(String.join(".", parts)));
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 29, 30})
    void acceptsExpiredTokenWithinConfiguredTolerance(long seconds) throws Exception {
        assertThat(properties.clockSkew().getSeconds()).isEqualTo(30);
        request(signed(builder -> builder.expiresAt(NOW.minusSeconds(seconds)))).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(longs = {31, 120})
    void rejectsExpiredTokenOutsideTolerance(long seconds) throws Exception {
        unauthorized(request(signed(builder -> builder.expiresAt(NOW.minusSeconds(seconds)))));
    }

    @Test
    void rejectsTokenWithoutExpiry() throws Exception {
        unauthorized(request(signed(builder -> builder.claims(claims -> claims.remove("exp")))));
    }

    @Test
    void rejectsAnotherSigningKey(@TempDir Path directory) throws Exception {
        var pair = JwtTestSupport.writeKeyPair(directory, 2048).keyPair();
        var otherEncoder = NimbusJwtEncoder.withKeyPair((RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate())
                .algorithm(SignatureAlgorithm.RS256).jwkPostProcessor(key -> key.keyID(properties.keyId())).build();
        String token = otherEncoder.encode(JwtEncoderParameters.from(jwtHeader(properties.keyId()), claims().build())).getTokenValue();
        unauthorized(request(token));
    }

    @Test
    void rejectsIncorrectIssuer() throws Exception {
        unauthorized(request(signed(builder -> builder.issuer("another-issuer"))));
    }

    @Test
    void rejectsIncorrectAudience() throws Exception {
        unauthorized(request(signed(builder -> builder.audience(List.of("another-api")))));
    }

    @Test
    void rejectsMissingSubject() throws Exception {
        unauthorized(request(signed(builder -> builder.claims(claims -> claims.remove("sub")))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-a-uuid", "1-1-1-1-1", " "})
    void rejectsInvalidSubject(String subject) throws Exception {
        unauthorized(request(signed(builder -> builder.subject(subject))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "not.a.jwt", "a.b.c.d"})
    void rejectsMalformedToken(String token) throws Exception {
        unauthorized(request(token));
    }

    @Test
    void acceptsDifferentKeyIdWhenSignatureMatchesTrustedKey() throws Exception {
        var pair = JwtTestSupport.testKeys().keyPair();
        var renamedEncoder = NimbusJwtEncoder.withKeyPair((RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate())
                .algorithm(SignatureAlgorithm.RS256).jwkPostProcessor(key -> key.keyID("other-key-id")).build();
        String token = renamedEncoder.encode(JwtEncoderParameters.from(jwtHeader("other-key-id"), claims().build())).getTokenValue();
        request(token).andExpect(status().isOk());
    }

    @Test
    void rejectsAlgorithmOtherThanRs256() throws Exception {
        var pair = JwtTestSupport.testKeys().keyPair();
        var rs512 = NimbusJwtEncoder.withKeyPair((RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate())
                .algorithm(SignatureAlgorithm.RS512).build();
        String token = rs512.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS512).type("JWT").build(), claims().build())).getTokenValue();
        unauthorized(request(token));
    }

    @Test
    void registrationRemainsPublicButInvalidBearerIsRejected() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("Campos inválidos"));
        unauthorized(mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid").content("{}")));
    }

    private ResultActions request(String token) throws Exception {
        return mvc.perform(get(ROUTE).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private void unauthorized(ResultActions response) throws Exception {
        response.andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(content().json(UNAUTHORIZED, org.springframework.test.json.JsonCompareMode.STRICT))
                .andExpect(jsonPath("$.instance").doesNotHaveJsonPath())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
    }

    private JwtClaimsSet.Builder claims() {
        return JwtClaimsSet.builder().subject(UUID.randomUUID().toString()).issuer(properties.issuer())
                .audience(List.of(properties.audience())).issuedAt(NOW.minusSeconds(300))
                .expiresAt(NOW.plusSeconds(900)).id(UUID.randomUUID().toString());
    }

    private JwsHeader jwtHeader(String kid) {
        return JwsHeader.with(SignatureAlgorithm.RS256).type("JWT").keyId(kid).build();
    }

    private String signed(Consumer<JwtClaimsSet.Builder> change) {
        var claims = claims();
        change.accept(claims);
        return encoder.encode(JwtEncoderParameters.from(jwtHeader(properties.keyId()), claims.build())).getTokenValue();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestClockConfig {
        @Bean
        @Primary
        Clock bearerTestClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @RestController
    static class ProtectedController {
        @GetMapping(ROUTE)
        AuthenticationView protectedRoute(Authentication authentication) {
            return new AuthenticationView(authentication.getName(),
                    authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
        }
    }

    record AuthenticationView(String subject, List<String> authorities) { }
}
