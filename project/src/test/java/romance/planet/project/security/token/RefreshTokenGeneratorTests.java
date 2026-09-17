package romance.planet.project.security.token;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import romance.planet.project.config.RefreshTokenConfig;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class RefreshTokenGeneratorTests {
    @Test
    void requestsExactly32BytesAndUsesUrlSafeBase64WithoutPadding() {
        AtomicReference<byte[]> buffer = new AtomicReference<>();
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        byte[] expected = new byte[32];
        Arrays.fill(expected, (byte) 0xff);
        expected[0] = (byte) 0xfb;
        // Deterministic source only in this test; production uses an unseeded SecureRandom.
        SecureRandom random = new SecureRandom() {
            @Override
            public void nextBytes(byte[] bytes) {
                calls.incrementAndGet();
                assertThat(bytes.length).isEqualTo(32);
                buffer.set(bytes);
                System.arraycopy(expected, 0, bytes, 0, expected.length);
            }
        };
        String token = new RefreshTokenGenerator(random).generate();
        assertThat(token.length()).isEqualTo(43);
        assertThat(token.matches("[A-Za-z0-9_-]{43}")).as("URL-safe, sem padding").isTrue();
        assertThat(Arrays.equals(Base64.getUrlDecoder().decode(token), expected)).as("bytes preservados na codificação").isTrue();
        assertThat(Arrays.equals(buffer.get(), new byte[32])).as("buffer temporário limpo").isTrue();
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void productionGeneratorReturnsDifferentSuccessiveValues() {
        // Regression check only, not a statistical proof of entropy.
        var generator = new RefreshTokenConfig().refreshTokenGenerator();
        String first = generator.generate();
        String second = generator.generate();
        assertThat(first.equals(second)).as("valores sucessivos distintos").isFalse();
        assertThat(Base64.getUrlDecoder().decode(first).length).isEqualTo(32);
        assertThat(Base64.getUrlDecoder().decode(second).length).isEqualTo(32);
    }

    @Test
    void issuedValueNeverAppearsInTextOrJsonIncludingNestedSerialization() {
        String token = new RefreshTokenConfig().refreshTokenGenerator().generate();
        var issued = new IssuedRefreshToken(token, Instant.parse("2026-10-17T12:00:00Z"));
        var mapper = JsonMapper.builder().build();
        assertThat(issued.toString().contains(token)).as("toString sem segredo").isFalse();
        var tree = mapper.valueToTree(issued);
        assertThat(tree.size()).isEqualTo(1);
        assertThat(tree.has("expiresAt")).isTrue();
        assertThat(tree.has("token")).isFalse();
        assertThat(mapper.writeValueAsString(java.util.Map.of("result", issued)).contains(token))
                .as("serialização aninhada sem segredo").isFalse();
        assertThat(issued.token().equals(token)).as("acesso explícito ao valor original").isTrue();
    }
}
