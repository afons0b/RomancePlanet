package romance.planet.project.auth.controller;

import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import romance.planet.project.api.error.ApiExceptionHandler;
import romance.planet.project.auth.dto.response.RegisterResponse;
import romance.planet.project.auth.exception.EmailAlreadyRegisteredException;
import romance.planet.project.auth.service.RegisterUserService;
import romance.planet.project.domain.user.UserStatus;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RegisterApiTests {
    private final RegisterUserService service = mock(RegisterUserService.class);
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(service, mock(romance.planet.project.auth.service.LoginService.class)))
                .setControllerAdvice(new ApiExceptionHandler())
                .alwaysExpect(jsonPath("$.instance").doesNotHaveJsonPath())
                .build();
    }

    @Test
    void returnsCreatedWithOnlyPublicFields() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.register(any())).thenReturn(new RegisterResponse(id, "Ana", "ana@example.com",
                UserStatus.ACTIVE, Instant.parse("2026-01-01T00:00:00Z")));
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(valid()))
                .andExpect(status().isCreated()).andExpect(header().string("Location", "/api/v1/users/" + id))
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.authSubject").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "{", "[]",
            "{\"displayName\":\" \",\"email\":\"ana@example.com\",\"password\":\"password123\"}",
            "{\"displayName\":\"A\",\"email\":\"ana@example.com\",\"password\":\"password123\"}",
            "{\"displayName\":\"Ana\",\"email\":\"invalid\",\"password\":\"password123\"}",
            "{\"displayName\":\"Ana\",\"email\":\" \",\"password\":\"password123\"}",
            "{\"displayName\":\"Ana\",\"email\":\"ana@example.com\",\"password\":\"short\"}",
            "{\"displayName\":\"Ana\",\"email\":\"ana@example.com\",\"password\":\"        \"}"})
    void invalidFieldsAndJsonReturnBadRequest(String json) throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(service);
    }

    @Test
    void rejectsOversizedFieldsAndMultibytePassword() throws Exception {
        for (String json : new String[]{valid().replace("Ana", "a".repeat(81)),
                valid().replace("ana@example.com", "a".repeat(243) + "@example.com"),
                valid().replace("password123", "p".repeat(73)),
                valid().replace("password123", "é".repeat(40))}) {
            mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(json))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void handlesDuplicatePrecheck() throws Exception {
        when(service.register(any())).thenThrow(new EmailAlreadyRegisteredException());
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(valid()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("E-mail já cadastrado"));
    }

    @Test
    void handlesUniqueEmailViolationWithoutExposingDatabaseDetails() throws Exception {
        when(service.register(any())).thenThrow(integrity("uq_users_email", "23505"));
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(valid()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("E-mail já cadastrado"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("uq_users_email"))));
    }

    @Test
    void otherIntegrityErrorsAndUnexpectedErrorsAreGeneric() throws Exception {
        for (RuntimeException failure : new RuntimeException[]{integrity("other_constraint", "23505"),
                integrity("uq_users_email", "23514"), new IllegalStateException("internal secret")}) {
            when(service.register(any())).thenThrow(failure);
            mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(valid()))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.detail").value("Erro interno do servidor"));
            reset(service);
        }
    }

    private DataIntegrityViolationException integrity(String constraint, String state) {
        return new DataIntegrityViolationException("internal SQL", new ConstraintViolationException(
                "internal SQL", new SQLException("internal details", state), constraint));
    }

    private String valid() {
        return "{\"displayName\":\"Ana\",\"email\":\"ana@example.com\",\"password\":\"password123\"}";
    }
}
