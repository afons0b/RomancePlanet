package romance.planet.project.domain.quiz;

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
import romance.planet.project.domain.couple.Couple;

@Entity
@Table(
        name = "daily_quizzes",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_daily_quizzes_couple_date",
                columnNames = {"couple_id", "quiz_date"}
        )
)
public class DailyQuiz {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "couple_id", nullable = false)
    private Couple couple;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private QuizQuestion question;

    @Column(name = "quiz_date", nullable = false)
    private LocalDate quizDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DailyQuizStatus status;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private QuizResult result;

    @Column(name = "awarded_points")
    private Integer awardedPoints;

    @Column(name = "completed_at")
    private Instant completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DailyQuiz() {
    }

    public UUID getId() { return id; }
    public Couple getCouple() { return couple; }
    public QuizQuestion getQuestion() { return question; }
    public LocalDate getQuizDate() { return quizDate; }
    public DailyQuizStatus getStatus() { return status; }
    public QuizResult getResult() { return result; }
    public Integer getAwardedPoints() { return awardedPoints; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
