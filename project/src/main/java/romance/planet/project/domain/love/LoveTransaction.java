package romance.planet.project.domain.love;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Immutable;
import romance.planet.project.domain.couple.Couple;
import romance.planet.project.domain.user.User;

@Entity
@Immutable
@Table(
        name = "love_transactions",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_love_transactions_source",
                columnNames = {"source_type", "source_id"}
        )
)
public class LoveTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "couple_id", nullable = false)
    private Couple couple;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id")
    private User actorUser;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private LoveTransactionType type;

    @Column(nullable = false)
    private int points;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 40)
    private LoveSourceType sourceType;

    @Column(name = "source_id", nullable = false)
    private UUID sourceId;

    @Column(name = "interaction_date", nullable = false)
    private LocalDate interactionDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LoveTransaction() {
    }

    public UUID getId() { return id; }
    public Couple getCouple() { return couple; }
    public User getActorUser() { return actorUser; }
    public LoveTransactionType getType() { return type; }
    public int getPoints() { return points; }
    public LoveSourceType getSourceType() { return sourceType; }
    public UUID getSourceId() { return sourceId; }
    public LocalDate getInteractionDate() { return interactionDate; }
    public Instant getCreatedAt() { return createdAt; }
}
