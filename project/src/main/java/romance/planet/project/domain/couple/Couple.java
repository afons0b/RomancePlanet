package romance.planet.project.domain.couple;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "couples")
public class Couple {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CoupleStatus status;

    @Column(nullable = false, length = 50)
    private String timezone;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_from_invite_id", nullable = false, unique = true)
    private CoupleInvite createdFromInvite;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    protected Couple() {
    }

    public UUID getId() { return id; }
    public CoupleStatus getStatus() { return status; }
    public String getTimezone() { return timezone; }
    public CoupleInvite getCreatedFromInvite() { return createdFromInvite; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getEndedAt() { return endedAt; }
}
