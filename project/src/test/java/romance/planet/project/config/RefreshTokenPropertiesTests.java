package romance.planet.project.config;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

class RefreshTokenPropertiesTests {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(RefreshTokenConfig.class);

    @Test
    void defaultsToThirtyDaysWithoutConfiguration() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(RefreshTokenProperties.class).ttl()).isEqualTo(Duration.ofDays(30));
        });
    }

    @Test
    void applicationYamlDefaultsToThirtyDays() {
        yamlRunner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(RefreshTokenProperties.class).ttl()).isEqualTo(Duration.ofDays(30));
        });
    }

    @Test
    void environmentVariableOverridesYamlDefault() {
        yamlRunner().withInitializer(context -> context.getEnvironment().getPropertySources().addFirst(
                new SystemEnvironmentPropertySource("refresh-test-env", Map.of("REFRESH_TOKEN_TTL", "7d"))))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(RefreshTokenProperties.class).ttl()).isEqualTo(Duration.ofDays(7));
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"0s", "-1s", "500ms", "PT1.5S", "1ns"})
    void rejectsNonPositiveOrFractionalDuration(String ttl) {
        runner.withPropertyValues("security.refresh-token.ttl=" + ttl)
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void acceptsWholeSeconds() {
        runner.withPropertyValues("security.refresh-token.ttl=1s").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(RefreshTokenProperties.class).ttl()).isEqualTo(Duration.ofSeconds(1));
        });
    }

    private ApplicationContextRunner yamlRunner() {
        return runner.withInitializer(context -> {
            try {
                var sources = new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yml"));
                sources.forEach(source -> context.getEnvironment().getPropertySources().addLast(source));
            } catch (java.io.IOException exception) {
                throw new IllegalStateException("Não foi possível carregar a configuração de teste");
            }
        });
    }
}
