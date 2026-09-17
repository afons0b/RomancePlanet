package romance.planet.project.auth.controller;

import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import romance.planet.project.auth.dto.request.LoginRequest;
import romance.planet.project.auth.dto.response.LoginResponse;
import romance.planet.project.auth.dto.request.RegisterRequest;
import romance.planet.project.auth.dto.response.RegisterResponse;
import romance.planet.project.auth.service.LoginService;
import romance.planet.project.auth.service.RegisterUserService;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final RegisterUserService registration;
    private final LoginService login;

    public AuthController(RegisterUserService registration, LoginService login) {
        this.registration = registration;
        this.login = login;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(login.login(request));
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        RegisterResponse response = registration.register(request);
        return ResponseEntity.created(URI.create("/api/v1/users/" + response.id())).body(response);
    }
}
