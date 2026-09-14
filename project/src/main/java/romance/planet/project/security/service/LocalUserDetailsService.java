package romance.planet.project.security.service;

import java.util.Locale;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import romance.planet.project.domain.user.AuthProvider;
import romance.planet.project.domain.user.User;
import romance.planet.project.repository.UserRepository;
import romance.planet.project.security.principal.LocalUserPrincipal;

@Service
public class LocalUserDetailsService implements UserDetailsService {
    private final UserRepository users;

    public LocalUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public LocalUserPrincipal loadUserByUsername(String email) throws UsernameNotFoundException {
        if (email == null || email.trim().isEmpty()) {
            throw unavailableUser();
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = users.findByEmail(normalizedEmail).orElseThrow(this::unavailableUser);
        if (user.getAuthProvider() != AuthProvider.LOCAL
                || user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
            throw unavailableUser();
        }
        return new LocalUserPrincipal(user.getId(), user.getEmail(), user.getPasswordHash(), user.getStatus());
    }

    private UsernameNotFoundException unavailableUser() {
        return new UsernameNotFoundException("Não foi possível autenticar o usuário");
    }
}
