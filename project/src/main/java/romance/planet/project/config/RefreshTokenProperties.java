package romance.planet.project.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "security.refresh-token")
public record RefreshTokenProperties(@NotNull @DefaultValue("30d") Duration ttl) {
    @AssertTrue(message = "A duração do refresh token deve ser positiva e usar segundos inteiros")
    public boolean isTtlValid() {
        return ttl != null && !ttl.isNegative() && !ttl.isZero() && ttl.getNano() == 0;
    }
}
