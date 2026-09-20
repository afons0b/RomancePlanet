package romance.planet.project.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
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
import romance.planet.project.auth.service.LoginTokenService;
import romance.planet.project.domain.auth.RefreshSession;
import romance.planet.project.domain.auth.RefreshToken;
import romance.planet.project.repository.RefreshSessionRepository;
import romance.planet.project.repository.RefreshTokenRepository;
import romance.planet.project.security.service.AccessTokenService;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "security.refresh-token.ttl=2d")
@Import(LoginTokenServiceIntegrationTests.FixedClockConfig.class)
class LoginTokenServiceIntegrationTests extends PostgresTestSupport {
    private static final Instant NOW = Instant.parse("2026-09-18T12:00:00Z");

    @Autowired LoginTokenService service;
    @MockitoSpyBean AccessTokenService accessTokens;
    @MockitoSpyBean RefreshSessionRepository sessions;
    @MockitoSpyBean RefreshTokenRepository tokens;
    @Autowired JdbcTemplate jdbc;
    private UUID userId;

    @BeforeEach
    void setup() {
        userId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, display_name, email, auth_provider, auth_subject, status)
                VALUES (?, 'Login token test', ?, 'GOOGLE', ?, 'ACTIVE')
                """, userId, "login-token-" + userId + "@example.com", userId.toString());
    }

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM refresh_sessions WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM users WHERE id = ?", userId);
    }

    @Test
    void commitsAccessAndRefreshTokensAsOneSuccessfulOperation() {
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        var response = service.issue(userId);
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThat(response.refreshExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(2)));
        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.toString()).doesNotContain(response.accessToken(), response.refreshToken());
        assertThat(sessionCount()).isOne();
        assertThat(tokenCount()).isOne();
        assertThat(jdbc.queryForObject("""
                SELECT generation FROM refresh_tokens t JOIN refresh_sessions s ON s.id = t.session_id
                WHERE s.user_id = ?
                """, Integer.class, userId)).isZero();
    }

    @Test
    void accessTokenFailureCreatesNoRefreshState() {
        var failure = new IllegalStateException("simulated signing failure");
        doThrow(failure).when(accessTokens).issue(userId);
        assertThatThrownBy(() -> service.issue(userId)).isSameAs(failure);
        assertThat(sessionCount()).isZero();
        assertThat(tokenCount()).isZero();
        verifyNoInteractions(sessions, tokens);
    }

    @Test
    void sessionPersistenceFailureRollsBackWholeIssuance() {
        doThrow(new DataIntegrityViolationException("simulated session failure"))
                .when(sessions).saveAndFlush(any(RefreshSession.class));
        assertThatThrownBy(() -> service.issue(userId)).isExactlyInstanceOf(IllegalStateException.class)
                .hasMessage("Não foi possível criar a sessão de refresh").hasNoCause();
        assertThat(sessionCount()).isZero();
        assertThat(tokenCount()).isZero();
        verify(tokens, never()).saveAndFlush(any(RefreshToken.class));
    }

    @Test
    void refreshTokenPersistenceFailureRollsBackFlushedSession() {
        doAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            assertThat(sessionCount()).isOne();
            throw new DataIntegrityViolationException("simulated refresh token failure");
        }).when(tokens).saveAndFlush(any(RefreshToken.class));
        assertThatThrownBy(() -> service.issue(userId)).isExactlyInstanceOf(IllegalStateException.class)
                .hasMessage("Não foi possível criar a sessão de refresh").hasNoCause();
        assertThat(sessionCount()).isZero();
        assertThat(tokenCount()).isZero();
    }

    private int sessionCount() {
        return jdbc.queryForObject("SELECT count(*) FROM refresh_sessions WHERE user_id = ?", Integer.class, userId);
    }

    private int tokenCount() {
        return jdbc.queryForObject("""
                SELECT count(*) FROM refresh_tokens t JOIN refresh_sessions s ON s.id = t.session_id
                WHERE s.user_id = ?
                """, Integer.class, userId);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock loginTokenTestClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
