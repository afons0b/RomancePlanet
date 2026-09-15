package romance.planet.project.security.validation;

import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.assertThat;

class JwtSubjectValidatorTests {
    private final JwtSubjectValidator validator = new JwtSubjectValidator();

    @Test
    void acceptsCompleteUuidInEitherCase() {
        String subject = UUID.randomUUID().toString();
        assertThat(validator.validate(jwt(subject)).hasErrors()).isFalse();
        assertThat(validator.validate(jwt(subject.toUpperCase(Locale.ROOT))).hasErrors()).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "not-a-uuid", "1-1-1-1-1", "123", " 00000000-0000-0000-0000-000000000000"})
    void rejectsAbsentOrNonCanonicalSubjectWithoutEchoingIt(String subject) {
        var result = validator.validate(jwt(subject));
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrors()).singleElement().satisfies(error -> {
            assertThat(error.getErrorCode()).isEqualTo("invalid_token");
            assertThat(error.getDescription()).isEqualTo("Token inválido");
        });
    }

    private Jwt jwt(String subject) {
        var builder = Jwt.withTokenValue("test-token-placeholder").header("alg", "RS256").claim("iss", "test");
        if (subject != null) {
            builder.subject(subject);
        }
        return builder.build();
    }
}
