package romance.planet.project.security.token;

import java.time.Instant;

public record IssuedAccessToken(String token, Instant expiresAt) {
    @Override
    public String toString() {
        return "IssuedAccessToken[expiresAt=" + expiresAt + "]";
    }
}
