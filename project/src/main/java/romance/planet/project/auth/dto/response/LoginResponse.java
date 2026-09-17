package romance.planet.project.auth.dto.response;

import java.time.Instant;

public record LoginResponse(String accessToken, String tokenType, Instant expiresAt) {
    @Override
    public String toString() {
        return "LoginResponse[expiresAt=" + expiresAt + "]";
    }
}
