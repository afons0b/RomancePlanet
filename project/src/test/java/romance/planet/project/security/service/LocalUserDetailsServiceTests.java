package romance.planet.project.security.service;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import romance.planet.project.domain.user.AuthProvider;
import romance.planet.project.domain.user.User;
import romance.planet.project.domain.user.UserStatus;
import romance.planet.project.repository.UserRepository;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LocalUserDetailsServiceTests {
    private static final String MESSAGE = "Não foi possível autenticar o usuário";
    private static final String HASH = "$2a$10$" + "a".repeat(53);
    private final UserRepository users = mock(UserRepository.class);
    private final LocalUserDetailsService service = new LocalUserDetailsService(users);

    @Test
    void normalizesEmailUsingRootLocaleBeforeLookup() {
        User user = User.registerLocal("Teste", "i@example.com", HASH);
        when(users.findByEmail("i@example.com")).thenReturn(Optional.of(user));
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            var principal = service.loadUserByUsername("  I@EXAMPLE.COM  ");
            assertThat(principal.getId()).isEqualTo(user.getId());
            assertThat(principal.getEmail()).isEqualTo("i@example.com");
            assertThat(principal.getPassword()).isEqualTo(HASH);
            assertThat((Object) principal).isNotInstanceOf(User.class);
            verify(users).findByEmail("i@example.com");
        } finally {
            Locale.setDefault(previous);
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void rejectsMissingEmailWithoutQueryingRepository(String email) {
        assertThatThrownBy(() -> service.loadUserByUsername(email))
                .isInstanceOf(UsernameNotFoundException.class).hasMessage(MESSAGE).hasNoCause();
        verifyNoInteractions(users);
    }

    @Test
    void missingUserProducesGenericFailure() {
        when(users.findByEmail("absent@example.com")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.loadUserByUsername("absent@example.com"))
                .isInstanceOf(UsernameNotFoundException.class).hasMessage(MESSAGE).hasNoCause();
    }

    @ParameterizedTest
    @EnumSource(value = AuthProvider.class, names = {"GOOGLE", "APPLE"})
    void incompatibleProviderProducesSameGenericFailure(AuthProvider provider) {
        User user = mock(User.class);
        when(user.getAuthProvider()).thenReturn(provider);
        when(users.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> service.loadUserByUsername("test@example.com"))
                .isInstanceOf(UsernameNotFoundException.class).hasMessage(MESSAGE).hasNoCause();
    }

    @ParameterizedTest
    @EnumSource(UserStatus.class)
    void preservesRestrictiveStatusInPrincipal(UserStatus status) {
        User user = mock(User.class);
        when(user.getId()).thenReturn(UUID.randomUUID());
        when(user.getEmail()).thenReturn("test@example.com");
        when(user.getPasswordHash()).thenReturn(HASH);
        when(user.getAuthProvider()).thenReturn(AuthProvider.LOCAL);
        when(user.getStatus()).thenReturn(status);
        when(users.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        var principal = service.loadUserByUsername("test@example.com");
        assertThat(principal.isEnabled()).isEqualTo(status != UserStatus.DELETED);
        assertThat(principal.isAccountNonLocked()).isEqualTo(status != UserStatus.BLOCKED);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void localUserWithoutUsableHashProducesGenericFailure(String hash) {
        User user = mock(User.class);
        when(user.getAuthProvider()).thenReturn(AuthProvider.LOCAL);
        when(user.getPasswordHash()).thenReturn(hash);
        when(users.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> service.loadUserByUsername("test@example.com"))
                .isInstanceOf(UsernameNotFoundException.class).hasMessage(MESSAGE).hasNoCause();
    }
}
