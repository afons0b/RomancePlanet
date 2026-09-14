package romance.planet.project.security;

import jakarta.servlet.DispatcherType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import romance.planet.project.PostgresTestSupport;
import romance.planet.project.api.error.ApiProblemDetail;
import romance.planet.project.security.handler.ApiAccessDeniedHandler;
import romance.planet.project.security.service.LocalUserDetailsService;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(SecurityIntegrationTests.ProtectedTestController.class)
class SecurityIntegrationTests extends PostgresTestSupport {
    @Autowired WebApplicationContext context;
    @Autowired ObjectMapper objectMapper;
    @Autowired ApiAccessDeniedHandler accessDeniedHandler;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .alwaysExpect(result -> assertThat(result.getRequest().getSession(false)).isNull())
                .alwaysExpect(header().doesNotExist("Set-Cookie"))
                .build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/security-test/protected", "/error", "/api/v1/auth/register", "/login"})
    void anonymousRequestsRequireAuthenticationWithPublicProblemContract(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").value("Autenticação necessária"))
                .andExpect(jsonPath("$.instance").doesNotHaveJsonPath())
                .andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(content().json(objectMapper.writeValueAsString(
                        new ApiProblemDetail(HttpStatus.UNAUTHORIZED, "Autenticação necessária")),
                        org.springframework.test.json.JsonCompareMode.STRICT));
    }

    @Test
    void invalidRegistrationIsPublicAndKeepsMvcErrorContract() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.instance").doesNotHaveJsonPath());
    }

    @Test
    void authenticatedRequestCanReachProtectedRouteWithoutPersistingAuthentication() throws Exception {
        mvc.perform(get("/security-test/protected").with(user("test-user")))
                .andExpect(status().isOk()).andExpect(content().string("ok"));
        mvc.perform(get("/security-test/protected")).andExpect(status().isUnauthorized());
    }

    @Test
    void internalErrorDispatchIsAllowedWithoutAuthentication() throws Exception {
        mvc.perform(get("/security-test/protected").with(request -> {
                    request.setDispatcherType(DispatcherType.ERROR);
                    return request;
                }))
                .andExpect(status().isOk());
    }

    @Test
    void basicHeaderDoesNotEnableBasicAuthentication() throws Exception {
        mvc.perform(get("/security-test/protected").header("Authorization", "Basic invalid-test-value"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Autenticação necessária"))
                .andExpect(jsonPath("$.instance").doesNotHaveJsonPath())
                .andExpect(header().doesNotExist("WWW-Authenticate"));
    }

    @Test
    void accessDeniedHandlerUsesSameProblemContractForAuthenticatedUser() throws Exception {
        var request = new MockHttpServletRequest();
        request.setUserPrincipal(UsernamePasswordAuthenticationToken.authenticated(
                "test-user", null, AuthorityUtils.NO_AUTHORITIES));
        var response = new MockHttpServletResponse();
        accessDeniedHandler.handle(request, response,
                new AccessDeniedException("Internal exception SQL token details"));
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(objectMapper.readTree(response.getContentAsByteArray()).size()).isEqualTo(3);
        assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(objectMapper.readTree(response.getContentAsByteArray())).isEqualTo(
                objectMapper.valueToTree(new ApiProblemDetail(HttpStatus.FORBIDDEN, "Acesso negado")));
        assertThat(response.getContentAsString()).doesNotContain("instance", "Internal", "SQL", "token", "exception");
        assertThat(objectMapper.readTree(response.getContentAsByteArray()).get("status").asInt()).isEqualTo(403);
        assertThat(objectMapper.readTree(response.getContentAsByteArray()).get("title").asText()).isEqualTo("Forbidden");
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void onlyLocalUserDetailsServiceIsConfigured() {
        assertThat(context.getBeansOfType(UserDetailsService.class)).hasSize(1);
        assertThat(context.getBean(UserDetailsService.class)).isInstanceOf(LocalUserDetailsService.class);
    }

    @RestController
    static class ProtectedTestController {
        @GetMapping("/security-test/protected")
        String protectedRoute() {
            return "ok";
        }
    }
}
