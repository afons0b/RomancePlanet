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
@Table(name = "refresh_tokens")
public class RefreshToken {
    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private UUID sessionId;

    @Getter(AccessLevel.NONE)
    @Column(name = "token_hash", nullable = false, updatable = false, columnDefinition = "bytea")
    private byte[] tokenHash;

    @Column(nullable = false, updatable = false)
    private int generation;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    // The first token in a session has generation 0; later generations are persisted separately.
    public static RefreshToken create(UUID sessionId, byte[] tokenHash, int generation, Instant createdAt) {
        Objects.requireNonNull(sessionId, "UUID da sessão é obrigatório");
        Objects.requireNonNull(tokenHash, "Hash é obrigatório");
        Objects.requireNonNull(createdAt, "Data de criação é obrigatória");
        if (tokenHash.length != 32) {
            throw new IllegalArgumentException("Hash deve conter exatamente 32 bytes");
        }
        if (generation < 0) {
            throw new IllegalArgumentException("Geração não pode ser negativa");
        }
        RefreshToken token = new RefreshToken();
        token.id = UUID.randomUUID();
        token.sessionId = sessionId;
        token.tokenHash = tokenHash.clone();
        token.generation = generation;
        token.createdAt = createdAt;
        return token;
    }

    public byte[] getTokenHash() {
        return tokenHash == null ? null : tokenHash.clone();
    }

    @Override
    public String toString() {
        return "RefreshToken[id=" + id + ", generation=" + generation + "]";
    }
}
