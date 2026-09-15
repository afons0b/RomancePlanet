package romance.planet.project.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import org.springframework.core.io.FileSystemResource;
import romance.planet.project.security.keys.JwtRsaKeyPair;
import static org.mockito.Mockito.*;
import java.time.Duration;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import romance.planet.project.JwtTestSupport;

import static org.assertj.core.api.Assertions.assertThat;

class JwtConfigTests {
    private ApplicationContextRunner runner() {
        var keys = JwtTestSupport.testKeys();
        return new ApplicationContextRunner().withUserConfiguration(JwtConfig.class)
                .withPropertyValues(
                        "security.jwt.issuer=romance-planet",
                        "security.jwt.audience=romance-planet-api",
                        "security.jwt.key-id=romance-planet-local",
                        "security.jwt.access-token-ttl=15m",
                        "security.jwt.clock-skew=30s",
                        "security.jwt.public-key=" + keys.publicKey().toUri(),
                        "security.jwt.private-key=" + keys.privateKey().toUri());
    }

    @Test
    void loadsEachResourceOncePerContextForBothEncoderAndDecoder() throws Exception {
        var keys = JwtTestSupport.testKeys();
        var publicResource = spy(new FileSystemResource(keys.publicKey()));
        var privateResource = spy(new FileSystemResource(keys.privateKey()));
        var configured = runner().withInitializer(context -> context.addProtocolResolver((location, loader) ->
                switch (location) {
                    case "counted:public" -> publicResource;
                    case "counted:private" -> privateResource;
                    default -> null;
                }))
                .withPropertyValues("security.jwt.public-key=counted:public",
                        "security.jwt.private-key=counted:private");
        configured.run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(JwtRsaKeyPair.class);
            var pair = context.getBean(JwtRsaKeyPair.class);
            context.getBean(JwtEncoder.class);
            context.getBean(JwtDecoder.class);
            assertThat(context.getBean(JwtRsaKeyPair.class)).isSameAs(pair);
        });
        verify(publicResource, times(1)).getInputStream();
        verify(privateResource, times(1)).getInputStream();
        // A new context must load its own pair, without a static cache.
        configured.run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(JwtEncoder.class).hasSingleBean(JwtDecoder.class);
        });
        verify(publicResource, times(2)).getInputStream();
        verify(privateResource, times(2)).getInputStream();
    }

    @Test
    void initializesWithValidExternalKeysAndMetadata() {
        runner().run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(JwtEncoder.class).hasSingleBean(JwtDecoder.class).hasSingleBean(Clock.class);
            assertThat(context.getBean(JwtProperties.class).accessTokenTtl()).isEqualTo(Duration.ofMinutes(15));
            assertThat(context.getBean(Clock.class).getZone()).isEqualTo(java.time.ZoneOffset.UTC);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"issuer", "audience", "key-id"})
    void rejectsBlankMetadata(String property) {
        runner().withPropertyValues("security.jwt." + property + "= ").run(context -> assertThat(context).hasFailed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0s", "-1s", "500ms"})
    void rejectsNonPositiveOrSubsecondTtl(String ttl) {
        runner().withPropertyValues("security.jwt.access-token-ttl=" + ttl)
                .run(context -> assertThat(context).hasFailed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"public-key", "private-key"})
    void rejectsMissingExternalFiles(String property, @TempDir Path directory) {
        runner().withPropertyValues("security.jwt." + property + "=" + directory.resolve("missing.pem").toUri())
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(IllegalStateException.class);
                });
    }

    @Test
    void requiresExternalKeyProperties() {
        new ApplicationContextRunner().withUserConfiguration(JwtConfig.class)
                .withPropertyValues("security.jwt.issuer=test", "security.jwt.audience=test",
                        "security.jwt.key-id=test", "security.jwt.access-token-ttl=15m")
                .run(context -> assertThat(context).hasFailed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"public-key", "private-key"})
    void rejectsUnreadableKeyResources(String property, @TempDir Path directory) {
        runner().withPropertyValues("security.jwt." + property + "=" + directory.toUri())
                .run(context -> assertThat(context).hasFailed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"public-key", "private-key"})
    void rejectsInvalidPemWithoutIncludingContentsInError(String property, @TempDir Path directory) throws Exception {
        String marker = "invalid-key-content-must-not-appear";
        Path file = Files.writeString(directory.resolve("invalid.pem"), marker);
        runner().withPropertyValues("security.jwt." + property + "=" + file.toUri()).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(IllegalStateException.class);
            assertThat(context.getStartupFailure()).hasStackTraceContaining("JWT");
            Throwable cause = context.getStartupFailure();
            while (cause != null) {
                assertThat(cause.getMessage()).doesNotContain(marker);
                cause = cause.getCause();
            }
        });
    }

    @ParameterizedTest
    @MethodSource("unsupportedFormats")
    void rejectsUnsupportedPemFormats(String property, String originalLabel, String wrongLabel,
            @TempDir Path directory) throws Exception {
        Path source = property.equals("private-key") ? JwtTestSupport.testKeys().privateKey()
                : JwtTestSupport.testKeys().publicKey();
        Path file = Files.writeString(directory.resolve("wrong-format.pem"),
                Files.readString(source).replace(originalLabel, wrongLabel));
        runner().withPropertyValues("security.jwt." + property + "=" + file.toUri())
                .run(context -> assertThat(context).hasFailed());
    }

    static Stream<Arguments> unsupportedFormats() {
        return Stream.of(Arguments.of("private-key", "PRIVATE KEY", "RSA PRIVATE KEY"),
                Arguments.of("public-key", "PUBLIC KEY", "RSA PUBLIC KEY"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1s", "61s", "500ms"})
    void rejectsInvalidClockSkew(String skew) {
        runner().withPropertyValues("security.jwt.clock-skew=" + skew)
                .run(context -> assertThat(context).hasFailed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0s", "30s", "60s"})
    void acceptsBoundedClockSkew(String skew) {
        runner().withPropertyValues("security.jwt.clock-skew=" + skew)
                .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void rejectsSmallRsaKeys(@TempDir Path directory) throws Exception {
        var small = JwtTestSupport.writeKeyPair(directory, 1024);
        runner().withPropertyValues("security.jwt.public-key=" + small.publicKey().toUri(),
                        "security.jwt.private-key=" + small.privateKey().toUri())
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("As chaves JWT devem ser RSA com pelo menos 2048 bits");
                });
    }

    @Test
    void rejectsMismatchedKeys(@TempDir Path directory) throws Exception {
        var other = JwtTestSupport.writeKeyPair(directory, 2048);
        runner().withPropertyValues("security.jwt.public-key=" + other.publicKey().toUri())
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("As chaves JWT pública e privada não formam um par válido");
                });
    }
}
