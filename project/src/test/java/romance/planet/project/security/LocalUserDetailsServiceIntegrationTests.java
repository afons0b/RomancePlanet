package romance.planet.project.security;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.transaction.annotation.Transactional;
import romance.planet.project.PostgresTestSupport;
import romance.planet.project.domain.user.AuthProvider;
import romance.planet.project.domain.user.UserStatus;
import romance.planet.project.repository.UserRepository;
import romance.planet.project.security.service.LocalUserDetailsService;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class LocalUserDetailsServiceIntegrationTests extends PostgresTestSupport {
    private static final String HASH = "$2a$10$" + "a".repeat(53);
    private static final String MESSAGE = "Não foi possível autenticar o usuário";
    @Autowired LocalUserDetailsService service;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;

    @ParameterizedTest
    @EnumSource(UserStatus.class)
    void loadsLocalUserFromPostgresWithCorrectAccountState(UserStatus status) {
        UUID id = insertUser(AuthProvider.LOCAL, status);
        String email = email(id);
        var principal = service.loadUserByUsername("  " + email.toUpperCase(java.util.Locale.ROOT) + "  ");
        assertThat(principal.getId()).isEqualTo(id);
        assertThat(principal.getEmail()).isEqualTo(email);
        assertThat(principal.getPassword()).isEqualTo(HASH);
        assertThat(principal.isEnabled()).isEqualTo(status != UserStatus.DELETED);
        assertThat(principal.isAccountNonLocked()).isEqualTo(status != UserStatus.BLOCKED);
        assertThat(principal.getAuthorities()).isEmpty();
        String json = objectMapper.writeValueAsString(principal);
        assertThat(json).doesNotContain("password", "passwordHash", HASH, "authSubject");
        principal.eraseCredentials();
        assertThat(principal.getPassword()).isNull();
        assertThat(users.findByEmail(email).orElseThrow().getPasswordHash()).isEqualTo(HASH);
    }

    @ParameterizedTest
    @EnumSource(value = AuthProvider.class, names = {"GOOGLE", "APPLE"})
    void rejectsOtherProvidersEvenIfTheyHavePasswordHash(AuthProvider provider) {
        UUID id = insertUser(provider, UserStatus.ACTIVE);
        assertThatThrownBy(() -> service.loadUserByUsername(email(id)))
                .isInstanceOf(UsernameNotFoundException.class).hasMessage(MESSAGE).hasNoCause();
    }

    @Test
    void nonexistentEmailReturnsSameGenericFailure() {
        assertThatThrownBy(() -> service.loadUserByUsername(email(UUID.randomUUID())))
                .isInstanceOf(UsernameNotFoundException.class).hasMessage(MESSAGE).hasNoCause();
    }

    private UUID insertUser(AuthProvider provider, UserStatus status) {
        UUID id = UUID.randomUUID();
        // Fixtures only: no production entity mutators or migrations are needed.
        jdbc.update("""
                INSERT INTO users (id, display_name, email, password_hash, auth_provider, auth_subject, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, "Teste", email(id), HASH, provider.name(),
                provider == AuthProvider.LOCAL ? null : id.toString(), status.name());
        return id;
    }

    private String email(UUID id) {
        return "user-" + id + "@example.com";
    }
}
