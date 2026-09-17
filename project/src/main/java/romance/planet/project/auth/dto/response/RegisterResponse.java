package romance.planet.project.auth.dto.response;

import java.time.Instant;
import java.util.UUID;
import romance.planet.project.domain.user.User;
import romance.planet.project.domain.user.UserStatus;

public record RegisterResponse(UUID id, String displayName, String email,
                               UserStatus status, Instant createdAt) {
    public static RegisterResponse from(User user) {
        return new RegisterResponse(user.getId(), user.getDisplayName(), user.getEmail(),
                user.getStatus(), user.getCreatedAt());
    }
}
