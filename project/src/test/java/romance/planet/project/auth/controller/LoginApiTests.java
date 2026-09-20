package romance.planet.project.auth.controller;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import romance.planet.project.api.error.ApiExceptionHandler;
import romance.planet.project.auth.dto.response.LoginResponse;
import romance.planet.project.auth.service.LoginService;
import romance.planet.project.auth.service.LoginTokenService;
import romance.planet.project.auth.service.RegisterUserService;
import romance.planet.project.domain.user.UserStatus;
import romance.planet.project.security.principal.LocalUserPrincipal;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LoginApiTests {
    private final AuthenticationManager manager = mock(AuthenticationManager.class);
    private final LoginTokenService tokens = mock(LoginTokenService.class);
    private final JsonMapper mapper = JsonMapper.builder().build();
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(mock(RegisterUserService.class), new LoginService(manager, tokens)))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    @Test
    void successHasOnlyTokenContractAndNoStore() throws Exception {
        success();
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body("x")))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("""
                        {"accessToken":"access-placeholder","tokenType":"Bearer","expiresAt":"2026-01-01T00:15:00Z",
                         "refreshToken":"refresh-placeholder","refreshExpiresAt":"2026-01-31T00:00:00Z"}
                        """, org.springframework.test.json.JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "{", "[]", "{\"email\":\"invalid\",\"password\":\"x\"}",
            "{\"email\":\"ana@example.com\",\"password\":\"\"}"})
    void invalidRequestIsBadRequest(String body) throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.instance").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath());
        verifyNoInteractions(manager, tokens);
    }

    @Test
    void bcryptLimitUsesUtf8BytesWithoutRegistrationMinimum() throws Exception {
        success();
        for (String valid : new String[]{"x", " ", "é".repeat(36)}) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body(valid)))
                    .andExpect(status().isOk());
        }
        clearInvocations(manager, tokens);
        for (String invalid : new String[]{"é".repeat(37), "x".repeat(73)}) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body(invalid)))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(invalid))));
        }
        verifyNoInteractions(manager, tokens);
    }

    @Test
    void rejectedCredentialsAndAccountStatesHaveIdenticalPublicResponse() throws Exception {
        for (RuntimeException failure : new RuntimeException[]{new BadCredentialsException("secret"),
                new LockedException("secret"), new DisabledException("secret"),
                new AccountExpiredException("secret"), new CredentialsExpiredException("secret")}) {
            when(manager.authenticate(any())).thenThrow(failure);
            error(401, "Unauthorized", "Credenciais inválidas");
            reset(manager);
        }
        verifyNoInteractions(tokens);
    }

    @Test
    void internalAuthenticationAndDatabaseFailuresRemainGeneric500() throws Exception {
        for (RuntimeException failure : new RuntimeException[]{new InternalAuthenticationServiceException("secret SQL"),
                new org.springframework.dao.DataAccessResourceFailureException("secret SQL")}) {
            when(manager.authenticate(any())).thenThrow(failure);
            error(500, "Internal Server Error", "Erro interno do servidor");
            reset(manager);
        }
        verifyNoInteractions(tokens);
    }

    @Test
    void tokenIssuanceFailureRemainsGeneric500() throws Exception {
        success();
        when(tokens.issue(any())).thenThrow(new IllegalStateException("secret key"));
        error(500, "Internal Server Error", "Erro interno do servidor");
    }

    private void success() {
        var principal = new LocalUserPrincipal(UUID.randomUUID(), "ana@example.com", "unused", UserStatus.ACTIVE);
        when(manager.authenticate(any())).thenReturn(UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        when(tokens.issue(any())).thenReturn(new LoginResponse(
                "access-placeholder",
                "Bearer",
                Instant.parse("2026-01-01T00:15:00Z"),
                "refresh-placeholder",
                Instant.parse("2026-01-31T00:00:00Z")));
    }

    private String body(String password) {
        return mapper.writeValueAsString(Map.of("email", "ana@example.com", "password", password));
    }

    private void error(int code, String title, String detail) throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body(UUID.randomUUID().toString())))
                .andExpect(status().is(code)).andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(content().json(mapper.writeValueAsString(Map.of("status", code, "title", title, "detail", detail)),
                        org.springframework.test.json.JsonCompareMode.STRICT));
    }
}
