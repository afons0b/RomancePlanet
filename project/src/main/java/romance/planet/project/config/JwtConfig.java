package romance.planet.project.config;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import romance.planet.project.security.validation.JwtSubjectValidator;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public JwtEncoder jwtEncoder(JwtProperties properties) {
        RSAPublicKey publicKey = readPublicKey(properties.publicKey());
        RSAPrivateKey privateKey = readPrivateKey(properties.privateKey());
        validatePair(publicKey, privateKey);
        return NimbusJwtEncoder.withKeyPair(publicKey, privateKey)
                .algorithm(SignatureAlgorithm.RS256)
                .jwkPostProcessor(key -> key.keyID(properties.keyId()))
                .build();
    }

    @Bean
    public JwtDecoder jwtDecoder(JwtProperties properties, Clock clock) {
        var decoder = NimbusJwtDecoder.withPublicKey(readPublicKey(properties.publicKey()))
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        var timestamps = new JwtTimestampValidator(properties.clockSkew());
        timestamps.setClock(clock);
        timestamps.setAllowEmptyExpiryClaim(false);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestamps,
                new JwtIssuerValidator(properties.issuer()),
                new JwtAudienceValidator(properties.audience()),
                new JwtSubjectValidator()));
        return decoder;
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
