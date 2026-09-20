package romance.planet.project.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import romance.planet.project.auth.dto.request.LoginRequest;
import romance.planet.project.auth.dto.response.LoginResponse;
import romance.planet.project.security.principal.LocalUserPrincipal;

@Service
@RequiredArgsConstructor
public class LoginService {
    private final AuthenticationManager authenticationManager;
    private final LoginTokenService tokens;

    public LoginResponse login(LoginRequest request) {
        var input = UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password());
        try {
            var authenticated = authenticationManager.authenticate(input);
            var principal = (LocalUserPrincipal) authenticated.getPrincipal();
            return tokens.issue(principal.getId());
        } finally {
            input.eraseCredentials();
        }
    }
}
