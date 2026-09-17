package romance.planet.project.auth;

import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.postgresql.util.PSQLException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import romance.planet.project.PostgresTestSupport;
import romance.planet.project.domain.auth.RefreshSession;
import romance.planet.project.domain.auth.RefreshToken;
import romance.planet.project.repository.RefreshSessionRepository;
import romance.planet.project.repository.RefreshTokenRepository;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class RefreshPersistenceIntegrationTests extends PostgresTestSupport {
    private static final Instant CREATED = Instant.parse("2026-09-17T12:00:00Z");
    private static final Instant EXPIRES = CREATED.plusSeconds(30 * 24 * 60 * 60);
    @Autowired RefreshSessionRepository sessions;
    @Autowired RefreshTokenRepository tokens;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;
    @Autowired Flyway flyway;
    @Autowired Environment environment;

    @Test
    void postgres17AppliesV9AndHibernateValidatesBothMappings() {
        assertThat(jdbc.queryForObject("SHOW server_version_num", Integer.class)).isBetween(170000, 179999);
        assertThat(flyway.info().current().getVersion().toString()).isEqualTo("9");
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        assertThat(entityManager.getMetamodel().entity(RefreshSession.class)).isNotNull();
        assertThat(entityManager.getMetamodel().entity(RefreshToken.class)).isNotNull();
        assertThat(jdbc.queryForList("""
                SELECT DISTINCT data_type FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name IN ('refresh_sessions', 'refresh_tokens')
                  AND column_name IN ('created_at', 'expires_at', 'revoked_at', 'consumed_at')
                """, String.class)).containsExactly("timestamp with time zone");
        assertThat(jdbc.queryForList("""
                SELECT indexname FROM pg_indexes WHERE schemaname = 'public'
                  AND tablename = 'refresh_sessions'
                """, String.class)).contains("idx_refresh_sessions_user_id", "idx_refresh_sessions_expires_at");
    }

    @Test
    void persistsMultipleIndependentSessionsForSameUser() {
        UUID user = insertUser();
        var first = sessions.saveAndFlush(RefreshSession.create(user, CREATED, EXPIRES));
        var second = sessions.saveAndFlush(RefreshSession.create(user, CREATED, EXPIRES));
        entityManager.clear();
        var loaded = sessions.findById(first.getId()).orElseThrow();
        assertThat(loaded.getUserId()).isEqualTo(user);
        assertThat(loaded.getCreatedAt()).isEqualTo(CREATED);
        assertThat(loaded.getExpiresAt()).isEqualTo(EXPIRES);
        assertThat(loaded.getRevokedAt()).isNull();
        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_sessions WHERE user_id = ?", Integer.class, user))
                .isEqualTo(2);
    }

    @Test
    void persistsOnlyHashAndDefensivelyCopiesInputAndOutput() throws Exception {
        var session = session();
        // Hashing is fixture preparation only; no production token generator exists in this stage.
        String original = "persistence-fixture-" + UUID.randomUUID();
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(original.getBytes(StandardCharsets.UTF_8));
        byte[] expected = hash.clone();
        // A session's first token uses generation 0.
        var token = RefreshToken.create(session.getId(), hash, 0, CREATED);
        Arrays.fill(hash, (byte) 0);
        Arrays.fill(token.getTokenHash(), (byte) 1);
        assertThat(token.getTokenHash()).containsExactly(expected);
        UUID id = tokens.saveAndFlush(token).getId();
        entityManager.clear();
        var loaded = tokens.findById(id).orElseThrow();
        assertThat(loaded.getSessionId()).isEqualTo(session.getId());
        assertThat(loaded.getGeneration()).isZero();
        assertThat(loaded.getCreatedAt()).isEqualTo(CREATED);
        assertThat(loaded.getConsumedAt()).isNull();
        Arrays.fill(loaded.getTokenHash(), (byte) 2);
        entityManager.flush();
        assertThat(jdbc.queryForObject("SELECT token_hash FROM refresh_tokens WHERE id = ?", byte[].class, id))
                .containsExactly(expected);
        assertThat(jdbc.queryForObject("SELECT octet_length(token_hash) FROM refresh_tokens WHERE id = ?", Integer.class, id))
                .isEqualTo(32);
        assertThat(jdbc.queryForObject("SELECT row_to_json(t)::text FROM refresh_tokens t WHERE id = ?", String.class, id))
                .doesNotContain(original);
        assertThat(jdbc.queryForList("""
                SELECT column_name FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'refresh_tokens'
                """, String.class)).containsExactlyInAnyOrder(
                        "id", "session_id", "token_hash", "generation", "created_at", "consumed_at");
        assertThat(loaded.toString()).isEqualTo("RefreshToken[id=" + id + ", generation=0]");
        assertThat(session.toString()).isEqualTo("RefreshSession[id=" + session.getId() + "]");
        assertThat(RefreshToken.class.getMethod("equals", Object.class).getDeclaringClass()).isEqualTo(Object.class);
        assertThat(RefreshToken.class.getMethod("hashCode").getDeclaringClass()).isEqualTo(Object.class);
    }

    @Test
    void tokenHashIsGloballyUniqueAcrossSessions() {
        var first = session();
        var second = session();
        tokens.saveAndFlush(RefreshToken.create(first.getId(), hash(1), 0, CREATED));
        violation(() -> insertToken(second.getId(), hash(1), 0, null), "23505", "uq_refresh_tokens_hash");
    }

    @Test
    void generationIsUniqueEvenForConsumedTokens() {
        var session = session();
        insertToken(session.getId(), hash(1), 0, CREATED);
        violation(() -> insertToken(session.getId(), hash(2), 0, CREATED),
                "23505", "uq_refresh_tokens_session_generation");
    }

    @Test
    void partialIndexRejectsSecondUnconsumedTokenWithDifferentGeneration() {
        var session = session();
        tokens.saveAndFlush(RefreshToken.create(session.getId(), hash(1), 0, CREATED));
        violation(() -> insertToken(session.getId(), hash(2), 1, null),
                "23505", "uq_refresh_tokens_unconsumed_session");
    }

    @Test
    void historyAllowsSeveralConsumedTokensAndOneUnconsumedToken() {
        var session = session();
        insertToken(session.getId(), hash(1), 0, CREATED);
        insertToken(session.getId(), hash(2), 1, CREATED.plusSeconds(1));
        var current = tokens.saveAndFlush(RefreshToken.create(session.getId(), hash(3), 2, CREATED.plusSeconds(2)));
        entityManager.clear();
        assertThat(tokens.findById(current.getId()).orElseThrow().getConsumedAt()).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE session_id = ?", Integer.class, session.getId()))
                .isEqualTo(3);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 31, 33})
    void databaseRejectsWrongHashSize(int length) {
        var session = session();
        violation(() -> insertToken(session.getId(), new byte[length], 0, null),
                "23514", "ck_refresh_tokens_hash_size");
    }

    @Test
    void databaseRejectsNegativeGeneration() {
        var session = session();
        violation(() -> insertToken(session.getId(), hash(1), -1, null),
                "23514", "ck_refresh_tokens_generation");
    }

    @ParameterizedTest
    @ValueSource(longs = {-1, 0})
    void databaseRequiresExpiryStrictlyAfterCreation(long offset) {
        var session = session();
        violation(() -> jdbc.update("UPDATE refresh_sessions SET expires_at = ? WHERE id = ?",
                Timestamp.from(CREATED.plusSeconds(offset)), session.getId()), "23514", "ck_refresh_sessions_expiry");
    }

    @Test
    void databaseRejectsRevocationBeforeCreation() {
        var session = session();
        violation(() -> jdbc.update("UPDATE refresh_sessions SET revoked_at = ? WHERE id = ?",
                Timestamp.from(CREATED.minusSeconds(1)), session.getId()), "23514", "ck_refresh_sessions_revocation");
    }

    @Test
    void databaseRejectsConsumptionBeforeCreation() {
        var session = session();
        violation(() -> insertToken(session.getId(), hash(1), 0, CREATED.minusSeconds(1)),
                "23514", "ck_refresh_tokens_consumption");
    }

    @Test
    void loadsRevocationAndConsumptionIncludingTimestampBoundary() {
        var session = session();
        UUID token = insertToken(session.getId(), hash(1), 0, CREATED);
        jdbc.update("UPDATE refresh_sessions SET revoked_at = ? WHERE id = ?", Timestamp.from(CREATED), session.getId());
        entityManager.clear();
        assertThat(sessions.findById(session.getId()).orElseThrow().getRevokedAt()).isEqualTo(CREATED);
        assertThat(tokens.findById(token).orElseThrow().getConsumedAt()).isEqualTo(CREATED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"id", "user_id", "created_at", "expires_at"})
    void sessionRequiredColumnsRejectNull(String column) {
        var session = session();
        // Column names come only from the fixed test cases above.
        violation(() -> jdbc.update("UPDATE refresh_sessions SET " + column + " = NULL WHERE id = ?", session.getId()),
                "23502", null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"id", "session_id", "token_hash", "generation", "created_at"})
    void tokenRequiredColumnsRejectNull(String column) {
        var session = session();
        UUID token = insertToken(session.getId(), hash(1), 0, null);
        violation(() -> jdbc.update("UPDATE refresh_tokens SET " + column + " = NULL WHERE id = ?", token), "23502", null);
    }

    @Test
    void missingUserIsRejectedByForeignKey() {
        violation(() -> jdbc.update("INSERT INTO refresh_sessions (id, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)",
                UUID.randomUUID(), UUID.randomUUID(), Timestamp.from(CREATED), Timestamp.from(EXPIRES)),
                "23503", "fk_refresh_sessions_user");
    }

    @Test
    void missingSessionIsRejectedByForeignKey() {
        violation(() -> insertToken(UUID.randomUUID(), hash(1), 0, null), "23503", "fk_refresh_tokens_session");
    }

    @Test
    void userDeletionIsRestrictedWhileSessionExists() {
        var session = session();
        violation(() -> jdbc.update("DELETE FROM users WHERE id = ?", session.getUserId()), "23503", "fk_refresh_sessions_user");
    }

    @Test
    void sessionDeletionCascadesOnlyToItsOwnTokens() {
        var first = session();
        var second = session();
        UUID history = insertToken(first.getId(), hash(1), 0, CREATED);
        UUID current = insertToken(first.getId(), hash(2), 1, null);
        UUID other = insertToken(second.getId(), hash(3), 0, null);
        sessions.deleteById(first.getId());
        sessions.flush();
        entityManager.clear();
        assertThat(tokens.findById(history)).isEmpty();
        assertThat(tokens.findById(current)).isEmpty();
        assertThat(tokens.findById(other)).isPresent();
        assertThat(sessions.findById(second.getId())).isPresent();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ?", Integer.class, first.getUserId())).isEqualTo(1);
    }

    @Test
    void factoriesRejectInvalidInitialStateWithoutIncludingHash() {
        UUID id = UUID.randomUUID();
        assertThatIllegalArgumentException().isThrownBy(() -> RefreshSession.create(id, CREATED, CREATED));
        assertThatIllegalArgumentException().isThrownBy(() -> RefreshSession.create(id, CREATED, CREATED.minusSeconds(1)));
        assertThatNullPointerException().isThrownBy(() -> RefreshSession.create(null, CREATED, EXPIRES));
        assertThatNullPointerException().isThrownBy(() -> RefreshSession.create(id, null, EXPIRES));
        assertThatNullPointerException().isThrownBy(() -> RefreshSession.create(id, CREATED, null));
        assertThatIllegalArgumentException().isThrownBy(() -> RefreshToken.create(id, hash(1), -1, CREATED));
        assertThatIllegalArgumentException().isThrownBy(() -> RefreshToken.create(id, new byte[31], 0, CREATED))
                .withMessage("Hash deve conter exatamente 32 bytes");
        assertThatNullPointerException().isThrownBy(() -> RefreshToken.create(null, hash(1), 0, CREATED));
        assertThatNullPointerException().isThrownBy(() -> RefreshToken.create(id, null, 0, CREATED));
        assertThatNullPointerException().isThrownBy(() -> RefreshToken.create(id, hash(1), 0, null));
    }

    private RefreshSession session() {
        return sessions.saveAndFlush(RefreshSession.create(insertUser(), CREATED, EXPIRES));
    }

    private UUID insertUser() {
        UUID id = UUID.randomUUID();
        // An external-provider fixture avoids generating or storing any password in these tests.
        jdbc.update("""
                INSERT INTO users (id, display_name, email, auth_provider, auth_subject, status)
                VALUES (?, 'Persistência', ?, 'GOOGLE', ?, 'ACTIVE')
                """, id, "refresh-" + id + "@example.com", id.toString());
        return id;
    }

    private UUID insertToken(UUID session, byte[] hash, int generation, Instant consumedAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO refresh_tokens (id, session_id, token_hash, generation, created_at, consumed_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, session, hash, generation, Timestamp.from(CREATED),
                consumedAt == null ? null : Timestamp.from(consumedAt));
        return id;
    }

    private byte[] hash(int marker) {
        byte[] hash = new byte[32];
        Arrays.fill(hash, (byte) marker);
        return hash;
    }

    private void violation(Runnable operation, String sqlState, String constraint) {
        // Every violating case has its own rollback-only test transaction; no query follows the error.
        assertThatThrownBy(operation::run).isInstanceOf(DataIntegrityViolationException.class).satisfies(error -> {
            Throwable cause = NestedExceptionUtils.getMostSpecificCause(error);
            assertThat(cause).isInstanceOf(PSQLException.class);
            var postgres = (PSQLException) cause;
            assertThat(postgres.getSQLState()).isEqualTo(sqlState);
            if (constraint != null) {
                assertThat(postgres.getServerErrorMessage().getConstraint()).isEqualTo(constraint);
            }
        });
    }
}
