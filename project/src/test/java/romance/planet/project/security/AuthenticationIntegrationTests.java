package romance.planet.project.security;

import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import romance.planet.project.PostgresTestSupport;
import romance.planet.project.domain.user.AuthProvider;
import romance.planet.project.domain.user.UserStatus;
import romance.planet.project.security.principal.LocalUserPrincipal;
import romance.planet.project.security.service.LocalUserDetailsService;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class AuthenticationIntegrationTests extends PostgresTestSupport {
    @Autowired AuthenticationManager authenticationManager;
    @Autowired DaoAuthenticationProvider provider;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired LocalUserDetailsService users;
    @Autowired JdbcTemplate jdbc;

    @Test
    void managerUsesDaoProviderAndPreservesSecurityDefaults() {
        assertThat(authenticationManager).isInstanceOf(ProviderManager.class);
        var manager = (ProviderManager) authenticationManager;
        assertThat(manager.getProviders()).containsExactly(provider);
        assertThat(manager.isEraseCredentialsAfterAuthentication()).isTrue();
        assertThat(provider.isHideUserNotFoundExceptions()).isTrue();
    }

    @Test
    void correctPasswordAuthenticatesAndErasesOnlyLoadedCredentials() {
        String password = UUID.randomUUID().toString();
        UUID id = insertUser(AuthProvider.LOCAL, UserStatus.ACTIVE, password);
        String storedHash = storedHash(id);
        Authentication first = authenticate("  " + email(id).toUpperCase(Locale.ROOT) + "  ", password);
        assertThat(first.isAuthenticated()).isTrue();
        assertThat(first.getCredentials()).isNull();
        assertThat(first.getPrincipal()).isInstanceOf(LocalUserPrincipal.class);
        var principal = (LocalUserPrincipal) first.getPrincipal();
        assertThat(principal.getId()).isEqualTo(id);
        assertThat(principal.getEmail()).isEqualTo(email(id));
        assertThat(principal.getPassword()).isNull();
        assertThat(storedHash(id)).isEqualTo(storedHash);
        assertThat(users.loadUserByUsername(email(id)).getPassword()).isEqualTo(storedHash);

        Authentication second = authenticate(email(id), password);
        assertThat(second.isAuthenticated()).isTrue();
        assertThat(second.getCredentials()).isNull();
        var secondPrincipal = (LocalUserPrincipal) second.getPrincipal();
        assertThat(secondPrincipal).isNotSameAs(principal);
        assertThat(secondPrincipal.getId()).isEqualTo(id);
        assertThat(secondPrincipal.getEmail()).isEqualTo(email(id));
        assertThat(secondPrincipal.getPassword()).isNull();
        assertThat(storedHash(id)).isEqualTo(storedHash);
    }

    @Test
    void wrongPasswordAndMissingUserHaveSameGenericFailure() {
        UUID id = insertUser(AuthProvider.LOCAL, UserStatus.ACTIVE, UUID.randomUUID().toString());
        String incorrectPassword = UUID.randomUUID().toString();
        Throwable wrongPassword = catchThrowable(() -> authenticate(email(id), incorrectPassword));
        Throwable missingUser = catchThrowable(() -> authenticate(email(UUID.randomUUID()), incorrectPassword));
        assertThat(wrongPassword).isExactlyInstanceOf(BadCredentialsException.class);
        assertThat(missingUser).isExactlyInstanceOf(BadCredentialsException.class)
                .hasMessage(wrongPassword.getMessage());
        assertThat(wrongPassword.getMessage()).doesNotContain(email(id), incorrectPassword);
    }

    @Test
    void blockedUserCannotAuthenticateEvenWithCorrectPassword() {
        String password = UUID.randomUUID().toString();
        UUID id = insertUser(AuthProvider.LOCAL, UserStatus.BLOCKED, password);
        assertThatThrownBy(() -> authenticate(email(id), password)).isExactlyInstanceOf(LockedException.class);
    }

    @Test
    void deletedUserCannotAuthenticateEvenWithCorrectPassword() {
        String password = UUID.randomUUID().toString();
        UUID id = insertUser(AuthProvider.LOCAL, UserStatus.DELETED, password);
        assertThatThrownBy(() -> authenticate(email(id), password)).isExactlyInstanceOf(DisabledException.class);
    }

    @ParameterizedTest
    @EnumSource(value = AuthProvider.class, names = {"GOOGLE", "APPLE"})
    void incompatibleProviderCannotAuthenticateEvenWithMatchingPassword(AuthProvider authProvider) {
        String password = UUID.randomUUID().toString();
        UUID id = insertUser(authProvider, UserStatus.ACTIVE, password);
        Throwable incompatible = catchThrowable(() -> authenticate(email(id), password));
        Throwable missing = catchThrowable(() -> authenticate(email(UUID.randomUUID()), password));
        assertThat(incompatible).isExactlyInstanceOf(BadCredentialsException.class)
                .hasMessage(missing.getMessage());
        assertThat(incompatible.getMessage()).doesNotContain(email(id), authProvider.name(), password);
    }

    private Authentication authenticate(String email, String password) {
        var request = UsernamePasswordAuthenticationToken.unauthenticated(email, password);
        try {
            return authenticationManager.authenticate(request);
        } finally {
            // ProviderManager erases the successful result; the caller owns the input token.
            request.eraseCredentials();
        }
    }

    private UUID insertUser(AuthProvider authProvider, UserStatus status, String password) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, display_name, email, password_hash, auth_provider, auth_subject, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, "Teste", email(id), passwordEncoder.encode(password), authProvider.name(),
                authProvider == AuthProvider.LOCAL ? null : id.toString(), status.name());
        return id;
    }

    private String storedHash(UUID id) {
        return jdbc.queryForObject("SELECT password_hash FROM users WHERE id = ?", String.class, id);
    }

    private String email(UUID id) {
        return "user-" + id + "@example.com";
    }
}
