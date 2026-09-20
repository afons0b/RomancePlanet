package romance.planet.project.auth.service;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import romance.planet.project.config.RefreshTokenProperties;
import romance.planet.project.domain.auth.RefreshSession;
import romance.planet.project.domain.auth.RefreshToken;
import romance.planet.project.repository.RefreshSessionRepository;
import romance.planet.project.repository.RefreshTokenRepository;
import romance.planet.project.security.token.IssuedRefreshToken;
import romance.planet.project.security.token.RefreshTokenGenerator;
import romance.planet.project.security.token.RefreshTokenHasher;

@Service
@RequiredArgsConstructor
public class RefreshSessionService {
    private final RefreshSessionRepository sessions;
    private final RefreshTokenRepository tokens;
    private final RefreshTokenGenerator generator;
    private final RefreshTokenHasher hasher;
    private final RefreshTokenProperties properties;
    private final Clock clock;

    @Transactional
    public IssuedRefreshToken create(UUID userId) {
        Objects.requireNonNull(userId, "UUID do usuário é obrigatório");
        var createdAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var expiresAt = createdAt.plus(properties.ttl());
        var session = RefreshSession.create(userId, createdAt, expiresAt);
        String original = generator.generate();
        byte[] hash = hasher.hash(original);
        try {
            // Scalar UUID references require the parent row to be flushed before the child.
            sessions.saveAndFlush(session);
            tokens.saveAndFlush(RefreshToken.create(session.getId(), hash, 0, createdAt));
            return new IssuedRefreshToken(original, expiresAt);
        } catch (DataAccessException exception) {
            // Database diagnostics can contain hash values; do not propagate them to callers.
            throw new IllegalStateException("Não foi possível criar a sessão de refresh");
        } finally {
            Arrays.fill(hash, (byte) 0);
        }
    }
}
