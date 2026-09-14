package romance.planet.project.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import romance.planet.project.PostgresTestSupport;
import romance.planet.project.domain.user.*;
import romance.planet.project.repository.UserRepository;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class RegisterIntegrationTests extends PostgresTestSupport {
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        users.deleteAll();
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void registersLocalUserAndRejectsDuplicateRequest() throws Exception {
        String json = "{\"displayName\":\" Ana   Maria \",\"email\":\" ANA@EXAMPLE.COM \",\"password\":\"password123\"}";
        var response = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.displayName").value("Ana Maria"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty()).andReturn().getResponse();
        User user = users.findAll().getFirst();
        assertThat(user.getId()).isNotNull();
        assertThat(response.getHeader("Location")).isEqualTo("/api/v1/users/" + user.getId());
        assertThat(user.getCreatedAt()).isNotNull();
        assertThat(user.getUpdatedAt()).isNotNull();
        assertThat(user.getAuthProvider()).isEqualTo(AuthProvider.LOCAL);
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getAuthSubject()).isNull();
        assertThat(user.getPasswordHash()).isNotEqualTo("password123");
        assertThat(encoder.matches("password123", user.getPasswordHash())).isTrue();
        assertThat(response.getContentAsString()).doesNotContain("password", "passwordHash", "authSubject", user.getPasswordHash());
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json.replace(" ANA@EXAMPLE.COM ", "ana@example.com")))
                .andExpect(status().isConflict());
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void postgresUniqueConstraintRejectsDuplicateEvenWithoutPrecheck() {
        String hash = encoder.encode("password123");
        users.saveAndFlush(User.registerLocal("Ana", "ana@example.com", hash));
        assertThatThrownBy(() -> users.saveAndFlush(User.registerLocal("Outra Ana", "ana@example.com", hash)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasStackTraceContaining("uq_users_email");
        assertThat(users.count()).isEqualTo(1);
    }
}
