package romance.planet.project.auth;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import romance.planet.project.PostgresTestSupport;
import romance.planet.project.domain.user.AuthProvider;
import romance.planet.project.domain.user.UserStatus;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
@Import(LoginIntegrationTests.ProtectedController.class)
class LoginIntegrationTests extends PostgresTestSupport {
    private static final String LOGIN = "/api/v1/auth/login";
    private static final String PROTECTED = "/login-test/protected";
    @Autowired WebApplicationContext context;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .alwaysExpect(result -> assertThat(result.getRequest().getSession(false)).isNull())
                .alwaysExpect(header().doesNotExist(HttpHeaders.SET_COOKIE)).build();
    }

    @Test
    void registrationThenLoginWithRealPasswordGrantsStatelessAccess() throws Exception {
        String email = email(UUID.randomUUID());
        String password = "  Senha-" + UUID.randomUUID() + "  ";
        var registered = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("displayName", "Ana Maria", "email", email,
                                "password", password))))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String id = mapper.readTree(registered.getContentAsByteArray()).get("id").asText();
        // Unicode external whitespace follows the registration DTO's strip semantics.
        var response = login(" \u2003" + email.toUpperCase(Locale.ROOT) + "\u2003 ", password)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty()).andReturn().getResponse();
        String token = mapper.readTree(response.getContentAsByteArray()).get("accessToken").asText();
        mvc.perform(get(PROTECTED).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andExpect(content().string(id));
        mvc.perform(get(PROTECTED)).andExpect(status().isUnauthorized());
        invalidCredentials(login(email, password.strip()));
    }

    @Test
    void wrongPasswordAndMissingUserReturnSameContract() throws Exception {
        UUID id = insertUser(AuthProvider.LOCAL, UserStatus.ACTIVE, UUID.randomUUID().toString());
        invalidCredentials(login(email(id), "incorrect"));
        invalidCredentials(login(email(UUID.randomUUID()), "incorrect"));
    }

    @ParameterizedTest
    @EnumSource(value = AuthProvider.class, names = {"GOOGLE", "APPLE"})
    void incompatibleProviderReturnsSameContract(AuthProvider provider) throws Exception {
        String password = UUID.randomUUID().toString();
        UUID id = insertUser(provider, UserStatus.ACTIVE, password);
        invalidCredentials(login(email(id), password));
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = {"BLOCKED", "DELETED"})
    void rejectedAccountReturnsSameContract(UserStatus status) throws Exception {
        String password = UUID.randomUUID().toString();
        UUID id = insertUser(AuthProvider.LOCAL, status, password);
        invalidCredentials(login(email(id), password));
    }

    @Test
    void invalidBearerIsRejectedBeforePublicLogin() throws Exception {
        mvc.perform(post(LOGIN).header(HttpHeaders.AUTHORIZATION, "Bearer invalid")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Autenticação necessária"));
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", email, "password", password))));
    }

    private void invalidCredentials(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(content().json("""
                        {"status":401,"title":"Unauthorized","detail":"Credenciais inválidas"}
                        """, org.springframework.test.json.JsonCompareMode.STRICT));
    }

    private UUID insertUser(AuthProvider provider, UserStatus status, String password) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, display_name, email, password_hash, auth_provider, auth_subject, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, "Teste", email(id), encoder.encode(password), provider.name(),
                provider == AuthProvider.LOCAL ? null : id.toString(), status.name());
        return id;
    }

    private String email(UUID id) {
        return "login-" + id + "@example.com";
    }

    @RestController
    static class ProtectedController {
        @GetMapping(PROTECTED)
        String subject(Authentication authentication) {
            return authentication.getName();
        }
    }
}
