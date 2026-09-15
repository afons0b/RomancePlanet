package romance.planet.project.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(
        @NotBlank String issuer,
        @NotBlank String audience,
        @NotBlank String keyId,
        @NotNull Duration accessTokenTtl,
        @NotNull Resource publicKey,
        @NotNull Resource privateKey
) {
    @AssertTrue(message = "A duração do access token deve usar segundos inteiros")
    public boolean isAccessTokenTtlWholeSeconds() {
        return accessTokenTtl == null || accessTokenTtl.getNano() == 0;
    }

    @AssertTrue(message = "A duração do access token deve ser estritamente positiva")
    public boolean isAccessTokenTtlPositive() {
        return accessTokenTtl != null && !accessTokenTtl.isZero() && !accessTokenTtl.isNegative();
    }
}
