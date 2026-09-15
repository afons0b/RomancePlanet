package romance.planet.project.security.keys;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;

public final class JwtKeyLoader {
    public JwtRsaKeyPair load(Resource publicKeyResource, Resource privateKeyResource) {
        RSAPublicKey publicKey = readPublicKey(publicKeyResource);
        RSAPrivateKey privateKey = readPrivateKey(privateKeyResource);
        validatePair(publicKey, privateKey);
        return new JwtRsaKeyPair(publicKey, privateKey);
    }

    private RSAPublicKey readPublicKey(Resource resource) {
        try (InputStream stream = resource.getInputStream()) {
            return RsaKeyConverters.x509().convert(stream);
        } catch (Exception exception) {
            throw new IllegalStateException("Chave pública JWT ausente, ilegível ou inválida; esperado RSA X.509 PEM");
        }
    }

    private RSAPrivateKey readPrivateKey(Resource resource) {
        try (InputStream stream = resource.getInputStream()) {
            return RsaKeyConverters.pkcs8().convert(stream);
        } catch (Exception exception) {
            throw new IllegalStateException("Chave privada JWT ausente, ilegível ou inválida; esperado RSA PKCS#8 PEM");
        }
    }

    private void validatePair(RSAPublicKey publicKey, RSAPrivateKey privateKey) {
        if (publicKey == null || privateKey == null
                || publicKey.getModulus().bitLength() < 2048 || privateKey.getModulus().bitLength() < 2048) {
            throw new IllegalStateException("As chaves JWT devem ser RSA com pelo menos 2048 bits");
        }
        try {
            byte[] challenge = "romance-planet-key-pair-check".getBytes(StandardCharsets.UTF_8);
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(challenge);
            byte[] signed = signature.sign();
            signature.initVerify(publicKey);
            signature.update(challenge);
            if (!signature.verify(signed)) {
                throw new IllegalStateException();
            }
        } catch (Exception exception) {
            throw new IllegalStateException("As chaves JWT pública e privada não formam um par válido");
        }
    }
}
