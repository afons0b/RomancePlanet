package romance.planet.project.auth.service;

import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import romance.planet.project.auth.dto.response.LoginResponse;
import romance.planet.project.security.service.AccessTokenService;

@Service
@RequiredArgsConstructor
public class LoginTokenService {
    private final AccessTokenService accessTokens;
    private final RefreshSessionService refreshSessions;

    @Transactional
    public LoginResponse issue(UUID userId) {
        Objects.requireNonNull(userId, "UUID do usuário é obrigatório");
        var access = accessTokens.issue(userId);
        var refresh = refreshSessions.create(userId);
        return new LoginResponse(
                access.token(),
                "Bearer",
                access.expiresAt(),
                refresh.token(),
                refresh.expiresAt());
    }
}
