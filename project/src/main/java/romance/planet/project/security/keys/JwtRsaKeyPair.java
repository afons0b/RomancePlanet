package romance.planet.project.security.keys;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE)
public final class JwtRsaKeyPair {
    private final RSAPublicKey publicKey;
    private final RSAPrivateKey privateKey;

    JwtRsaKeyPair(RSAPublicKey publicKey, RSAPrivateKey privateKey) {
        this.publicKey = publicKey;
        this.privateKey = privateKey;
    }

    @JsonIgnore
    public RSAPublicKey publicKey() {
        return publicKey;
    }

    @JsonIgnore
    public RSAPrivateKey privateKey() {
        return privateKey;
    }

    @Override
    public String toString() {
        return "JwtRsaKeyPair[redacted]";
    }
}
