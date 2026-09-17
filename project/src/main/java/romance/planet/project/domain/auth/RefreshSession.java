package romance.planet.project.domain.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "refresh_sessions")
public class RefreshSession {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    public static RefreshSession create(UUID userId, Instant createdAt, Instant expiresAt) {
        Objects.requireNonNull(userId, "UUID do usuário é obrigatório");
        Objects.requireNonNull(createdAt, "Data de criação é obrigatória");
        Objects.requireNonNull(expiresAt, "Data de expiração é obrigatória");
        if (!expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException("Expiração deve ser posterior à criação");
        }
        RefreshSession session = new RefreshSession();
        session.id = UUID.randomUUID();
        session.userId = userId;
        session.createdAt = createdAt;
        session.expiresAt = expiresAt;
        return session;
    }

    @Override
    public String toString() {
        return "RefreshSession[id=" + id + "]";
    }
}
