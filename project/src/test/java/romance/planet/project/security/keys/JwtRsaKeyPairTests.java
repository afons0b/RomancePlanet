package romance.planet.project.security.keys;

import org.junit.jupiter.api.Test;
import romance.planet.project.JwtTestSupport;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class JwtRsaKeyPairTests {
    private JwtRsaKeyPair keys() {
        var properties = JwtTestSupport.testProperties();
        return new JwtKeyLoader().load(properties.publicKey(), properties.privateKey());
    }

    @Test
    void toStringNeverIncludesKeyMaterial() {
        assertThat(keys().toString()).isEqualTo("JwtRsaKeyPair[redacted]");
    }

    @Test
    void serializationDoesNotExposeKeysAtRootOrNested() {
        var mapper = JsonMapper.builder().build();
        var pair = keys();
        assertThat(mapper.writeValueAsString(pair)).isEqualTo("{}");
        assertThat(mapper.writeValueAsString(java.util.Map.of("keys", pair))).isEqualTo("{\"keys\":{}}");
    }
}
