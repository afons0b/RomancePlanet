package romance.planet.project.auth.controller;

import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import romance.planet.project.auth.dto.RegisterRequest;
import romance.planet.project.auth.dto.RegisterResponse;
import romance.planet.project.auth.service.RegisterUserService;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final RegisterUserService registration;

    public AuthController(RegisterUserService registration) {
        this.registration = registration;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        RegisterResponse response = registration.register(request);
        return ResponseEntity.created(URI.create("/api/v1/users/" + response.id())).body(response);
    }
}
