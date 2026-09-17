package romance.planet.project.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import romance.planet.project.PostgresTestSupport;
import romance.planet.project.auth.service.RefreshSessionService;
import romance.planet.project.domain.auth.RefreshToken;
import romance.planet.project.repository.RefreshSessionRepository;
import romance.planet.project.repository.RefreshTokenRepository;
import romance.planet.project.security.token.RefreshTokenHasher;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "security.refresh-token.ttl=2d")
@Import(RefreshSessionIntegrationTests.FixedClockConfig.class)
class RefreshSessionIntegrationTests extends PostgresTestSupport {
    private static final Instant NOW = Instant.parse("2026-09-17T12:00:00Z");
    @Autowired RefreshSessionService service;
    @Autowired RefreshSessionRepository sessions;
    @MockitoSpyBean RefreshTokenRepository tokens;
    @Autowired RefreshTokenHasher hasher;
    @Autowired JdbcTemplate jdbc;
    private UUID userId;

    @BeforeEach
    void setup() {
        userId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, display_name, email, auth_provider, auth_subject, status)
                VALUES (?, 'Refresh test', ?, 'GOOGLE', ?, 'ACTIVE')
                """, userId, "refresh-session-" + userId + "@example.com", userId.toString());
    }

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM refresh_sessions WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM users WHERE id = ?", userId);
    }

    @Test
    void commitsSessionAndGenerationZeroWithConfiguredExpiryAndOnlyHash() {
        // No surrounding test transaction: database reads below see the service's committed work.
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        var issued = service.create(userId);
        assertThat(issued.expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(2)));
        UUID sessionId = jdbc.queryForObject("SELECT id FROM refresh_sessions WHERE user_id = ?", UUID.class, userId);
        var session = sessions.findById(sessionId).orElseThrow();
        assertThat(session.getCreatedAt()).isEqualTo(NOW);
        assertThat(session.getExpiresAt()).isEqualTo(issued.expiresAt());
        assertThat(session.getRevokedAt()).isNull();
        UUID tokenId = jdbc.queryForObject("SELECT id FROM refresh_tokens WHERE session_id = ?", UUID.class, sessionId);
        var token = tokens.findById(tokenId).orElseThrow();
        assertThat(token.getGeneration()).isZero();
        assertThat(token.getCreatedAt()).isEqualTo(NOW);
        assertThat(token.getConsumedAt()).isNull();
        assertThat(token.getTokenHash().length).isEqualTo(32);
        assertThat(Arrays.equals(token.getTokenHash(), hasher.hash(issued.token()))).as("somente SHA-256 persistido").isTrue();
        String row = jdbc.queryForObject("SELECT row_to_json(t)::text FROM refresh_tokens t WHERE id = ?", String.class, tokenId);
        assertThat(row.contains(issued.token())).as("banco sem valor original").isFalse();
        assertThat(issued.toString().contains(issued.token())).isFalse();
    }

    @Test
    void multipleCallsCreateIndependentSessionsForSameUser() {
        var first = service.create(userId);
        var second = service.create(userId);
        assertThat(first.token().equals(second.token())).isFalse();
        assertThat(sessionCount()).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM refresh_tokens t JOIN refresh_sessions s ON s.id = t.session_id
                WHERE s.user_id = ? AND t.generation = 0
                """, Integer.class, userId)).isEqualTo(2);
    }

    @Test
    void tokenPersistenceFailureRollsBackAlreadyFlushedSessionAndSanitizesDiagnostics() {
        doAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            assertThat(sessionCount()).isEqualTo(1);
            var token = call.getArgument(0, RefreshToken.class);
            // Simulate a driver diagnostic containing a hash, without logging or printing it.
            throw new DataIntegrityViolationException(java.util.HexFormat.of().formatHex(token.getTokenHash()));
        }).when(tokens).saveAndFlush(any(RefreshToken.class));
        Throwable failure = catchThrowable(() -> service.create(userId));
        // Boolean assertions avoid echoing a driver's sensitive diagnostic if this test regresses.
        assertThat(failure != null && failure.getClass() == IllegalStateException.class).isTrue();
        assertThat("Não foi possível criar a sessão de refresh".equals(failure.getMessage())).isTrue();
        assertThat(failure.getCause() == null).isTrue();
        assertThat(sessionCount()).isZero();
        verify(tokens, times(1)).saveAndFlush(any(RefreshToken.class));
    }

    @Test
    void sessionForeignKeyFailureLeavesNoSessionOrToken() {
        UUID absent = UUID.randomUUID();
        assertThatThrownBy(() -> service.create(absent)).isExactlyInstanceOf(IllegalStateException.class)
                .hasMessage("Não foi possível criar a sessão de refresh").hasNoCause();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_sessions WHERE user_id = ?", Integer.class, absent)).isZero();
        verify(tokens, never()).saveAndFlush(any(RefreshToken.class));
    }

    private int sessionCount() {
        return jdbc.queryForObject("SELECT count(*) FROM refresh_sessions WHERE user_id = ?", Integer.class, userId);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock refreshTestClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
