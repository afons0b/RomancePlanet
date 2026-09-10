package romance.planet.project.domain.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(nullable = false, length = 254, unique = true)
    private String email;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_provider", nullable = false, length = 30)
    private AuthProvider authProvider;

    @Column(name = "auth_subject", length = 255)
    private String authSubject;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static User registerLocal(String displayName, String email, String passwordHash) {
        if (displayName == null || displayName.isBlank()
                || displayName.length() < 2 || displayName.length() > 80) {
            throw new IllegalArgumentException("Invalid display name");
        }
        if (email == null || email.isBlank() || email.length() > 254
                || !email.equals(email.strip().toLowerCase(java.util.Locale.ROOT))) {
            throw new IllegalArgumentException("Invalid normalized email");
        }
        if (passwordHash == null || !passwordHash.matches("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}")) {
            throw new IllegalArgumentException("Invalid BCrypt hash");
        }
        User user = new User();
        user.id = UUID.randomUUID();
        user.createdAt = Instant.now();
        user.updatedAt = user.createdAt;
        user.displayName = displayName;
        user.email = email;
        user.passwordHash = passwordHash;
        user.authProvider = AuthProvider.LOCAL;
        user.authSubject = null;
        user.status = UserStatus.ACTIVE;
        return user;
    }

}
