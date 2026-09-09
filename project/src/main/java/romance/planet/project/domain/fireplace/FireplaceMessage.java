package romance.planet.project.domain.fireplace;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import romance.planet.project.domain.couple.Couple;
import romance.planet.project.domain.user.User;

@Entity
@Table(
        name = "fireplace_messages",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_fireplace_message_per_member_day",
                columnNames = {"couple_id", "author_id", "interaction_date"}
        )
)
public class FireplaceMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "couple_id", nullable = false)
    private Couple couple;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Column(name = "interaction_date", nullable = false)
    private LocalDate interactionDate;

    @Column(nullable = false, length = 280)
    private String content;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FireplaceMessage() {
    }

    public UUID getId() { return id; }
    public Couple getCouple() { return couple; }
    public User getAuthor() { return author; }
    public LocalDate getInteractionDate() { return interactionDate; }
    public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }
}
