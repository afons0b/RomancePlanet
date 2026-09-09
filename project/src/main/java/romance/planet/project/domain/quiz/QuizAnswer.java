package romance.planet.project.domain.quiz;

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
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import romance.planet.project.domain.user.User;

@Entity
@Table(
        name = "quiz_answers",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_quiz_answers_quiz_user",
                columnNames = {"daily_quiz_id", "user_id"}
        )
)
public class QuizAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "daily_quiz_id", nullable = false)
    private DailyQuiz dailyQuiz;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "answer_text", nullable = false, length = 500)
    private String answerText;

    @Column(name = "normalized_answer", nullable = false, length = 500)
    private String normalizedAnswer;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected QuizAnswer() {
    }

    public UUID getId() { return id; }
    public DailyQuiz getDailyQuiz() { return dailyQuiz; }
    public User getUser() { return user; }
    public String getAnswerText() { return answerText; }
    public String getNormalizedAnswer() { return normalizedAnswer; }
    public Instant getCreatedAt() { return createdAt; }
}
