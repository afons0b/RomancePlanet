package romance.planet.project.auth.service;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.*;
import romance.planet.project.auth.dto.request.LoginRequest;
import romance.planet.project.auth.dto.response.LoginResponse;
import romance.planet.project.domain.user.UserStatus;
import romance.planet.project.security.principal.LocalUserPrincipal;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoginServiceTests {
    private final AuthenticationManager manager = mock(AuthenticationManager.class);
    private final LoginTokenService tokens = mock(LoginTokenService.class);
    private final LoginService service = new LoginService(manager, tokens);

    @Test
    void usesAuthenticatedUuidPreservesPasswordAndClearsInput() {
        UUID id = UUID.randomUUID();
        String password = "  " + UUID.randomUUID() + "  ";
        var input = new java.util.concurrent.atomic.AtomicReference<org.springframework.security.core.Authentication>();
        when(manager.authenticate(any())).thenAnswer(call -> {
            var auth = call.getArgument(0, org.springframework.security.core.Authentication.class);
            input.set(auth);
            assertThat(auth.getName()).isEqualTo("ana@example.com");
            assertThat(auth.getCredentials()).isEqualTo(password);
            var principal = new LocalUserPrincipal(id, "ana@example.com", "unused", UserStatus.ACTIVE);
            principal.eraseCredentials();
            return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
        });
        Instant expiry = Instant.parse("2026-01-01T00:15:00Z");
        Instant refreshExpiry = Instant.parse("2026-01-31T00:00:00Z");
        when(tokens.issue(id)).thenReturn(new LoginResponse(
                "access-placeholder", "Bearer", expiry, "refresh-placeholder", refreshExpiry));
        var request = new LoginRequest("  ANA@EXAMPLE.COM  ", password);
        var response = service.login(request);
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresAt()).isEqualTo(expiry);
        assertThat(response.refreshExpiresAt()).isEqualTo(refreshExpiry);
        assertThat(response.accessToken()).isEqualTo("access-placeholder");
        assertThat(response.refreshToken()).isEqualTo("refresh-placeholder");
        assertThat(input.get().getCredentials()).isNull();
        assertThat(request.toString()).isEqualTo("LoginRequest[redacted]");
        assertThat(response.toString()).doesNotContain(response.accessToken(), response.refreshToken());
        verify(tokens).issue(id);
    }

    @Test
    void failedAuthenticationClearsInputAndNeverIssuesToken() {
        for (var failure : new AuthenticationExceptionForTest().failures()) {
            reset(manager);
            var input = new java.util.concurrent.atomic.AtomicReference<org.springframework.security.core.Authentication>();
            when(manager.authenticate(any())).thenAnswer(call -> {
                input.set(call.getArgument(0));
                throw failure;
            });
            assertThatThrownBy(() -> service.login(new LoginRequest("ana@example.com", UUID.randomUUID().toString())))
                    .isSameAs(failure);
            assertThat(input.get().getCredentials()).isNull();
            verifyNoInteractions(tokens);
        }
    }

    @Test
    void issuanceFailureAlsoClearsInputAndPropagates() {
        var input = new java.util.concurrent.atomic.AtomicReference<org.springframework.security.core.Authentication>();
        var principal = new LocalUserPrincipal(UUID.randomUUID(), "ana@example.com", "unused", UserStatus.ACTIVE);
        when(manager.authenticate(any())).thenAnswer(call -> {
            input.set(call.getArgument(0));
            return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
        });
        var failure = new IllegalStateException("internal signing error");
        when(tokens.issue(principal.getId())).thenThrow(failure);
        assertThatThrownBy(() -> service.login(new LoginRequest("ana@example.com", UUID.randomUUID().toString())))
                .isSameAs(failure);
        assertThat(input.get().getCredentials()).isNull();
    }

    private static class AuthenticationExceptionForTest {
        RuntimeException[] failures() {
            return new RuntimeException[]{new BadCredentialsException("internal"), new LockedException("internal"),
                    new DisabledException("internal"), new InternalAuthenticationServiceException("internal")};
        }
    }
}
