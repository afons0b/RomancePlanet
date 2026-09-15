package romance.planet.project.security.validation;

import java.util.UUID;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

public final class JwtSubjectValidator implements OAuth2TokenValidator<Jwt> {
    private static final OAuth2Error INVALID_SUBJECT = new OAuth2Error("invalid_token", "Token inválido", null);

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        String subject = jwt.getSubject();
        if (subject != null) {
            try {
                if (UUID.fromString(subject).toString().equalsIgnoreCase(subject)) {
                    return OAuth2TokenValidatorResult.success();
                }
            } catch (IllegalArgumentException exception) {
                // Return a stable error without including the received claim.
            }
        }
        return OAuth2TokenValidatorResult.failure(INVALID_SUBJECT);
    }
}
