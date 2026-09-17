package romance.planet.project.auth.service;

import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import romance.planet.project.auth.dto.request.RegisterRequest;
import romance.planet.project.auth.dto.response.RegisterResponse;
import romance.planet.project.auth.exception.EmailAlreadyRegisteredException;
import romance.planet.project.auth.exception.InvalidRegistrationException;
import romance.planet.project.domain.user.User;
import romance.planet.project.repository.UserRepository;

@Service
public class RegisterUserService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public RegisterUserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String name = request.displayName().replaceAll("(?U)\\s+", " ").strip();
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (name.length() < 2 || name.length() > 80) {
            throw new InvalidRegistrationException("Nome deve ter entre 2 e 80 caracteres após normalização");
        }
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }
        User user = User.registerLocal(name, email, passwordEncoder.encode(request.password()));
        return RegisterResponse.from(users.saveAndFlush(user));
    }
}
