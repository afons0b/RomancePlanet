package romance.planet.project.security.token;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.Objects;

// String cannot be erased from memory. Keep this value only for the flow delivering it to the client.
// A future HTTP DTO must explicitly select the token; this internal object must never be logged.
public record IssuedRefreshToken(@JsonIgnore String token, Instant expiresAt) {
    public IssuedRefreshToken {
        Objects.requireNonNull(token, "Refresh token é obrigatório");
        Objects.requireNonNull(expiresAt, "Data de expiração é obrigatória");
    }

    @Override
    public String toString() {
        return "IssuedRefreshToken[expiresAt=" + expiresAt + "]";
    }
}
