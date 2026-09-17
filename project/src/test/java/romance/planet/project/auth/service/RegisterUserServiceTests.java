package romance.planet.project.auth.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import romance.planet.project.auth.dto.request.RegisterRequest;
import romance.planet.project.auth.exception.EmailAlreadyRegisteredException;
import romance.planet.project.auth.exception.InvalidRegistrationException;
import romance.planet.project.domain.user.AuthProvider;
import romance.planet.project.domain.user.User;
import romance.planet.project.domain.user.UserStatus;
import romance.planet.project.repository.UserRepository;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class RegisterUserServiceTests {
    private final UserRepository users = mock(UserRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final RegisterUserService service = new RegisterUserService(users, encoder);

    @Test
    void normalizesBeforeLookupAndPersistenceAndHashesPassword() {
        when(users.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service.register(new RegisterRequest("  Ana   Maria  ", "  ANA@EXAMPLE.COM  ", "password123"));
        var order = inOrder(users);
        order.verify(users).existsByEmail("ana@example.com");
        var captor = ArgumentCaptor.forClass(User.class);
        order.verify(users).saveAndFlush(captor.capture());
        User user = captor.getValue();
        assertThat(user.getId()).isNotNull();
        assertThat(user.getCreatedAt()).isNotNull();
        assertThat(user.getUpdatedAt()).isEqualTo(user.getCreatedAt());
        assertThat(user.getDisplayName()).isEqualTo("Ana Maria");
        assertThat(user.getEmail()).isEqualTo("ana@example.com");
        assertThat(user.getPasswordHash()).isNotEqualTo("password123");
        assertThat(encoder.matches("password123", user.getPasswordHash())).isTrue();
        assertThat(user.getAuthProvider()).isEqualTo(AuthProvider.LOCAL);
        assertThat(user.getAuthSubject()).isNull();
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void rejectsExistingEmailBeforeSaving() {
        when(users.existsByEmail("ana@example.com")).thenReturn(true);
        assertThatThrownBy(() -> service.register(new RegisterRequest("Ana", "ANA@example.com", "password123")))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void rejectsNameThatBecomesTooShort() {
        assertThatThrownBy(() -> service.register(new RegisterRequest(" A ", "ana@example.com", "password123")))
                .isInstanceOf(InvalidRegistrationException.class);
        verifyNoInteractions(users);
    }
}
