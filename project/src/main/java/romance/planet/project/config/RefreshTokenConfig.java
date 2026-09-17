package romance.planet.project.config;

import java.security.SecureRandom;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import romance.planet.project.security.token.RefreshTokenGenerator;
import romance.planet.project.security.token.RefreshTokenHasher;

@Configuration
@EnableConfigurationProperties(RefreshTokenProperties.class)
public class RefreshTokenConfig {
    @Bean
    public RefreshTokenGenerator refreshTokenGenerator() {
        return new RefreshTokenGenerator(new SecureRandom());
    }

    @Bean
    public RefreshTokenHasher refreshTokenHasher() {
        return new RefreshTokenHasher();
    }
}
