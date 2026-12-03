package pro.kayouba.sharevault.web.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pro.kayouba.sharevault.config.ClockConfig;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Role;
import pro.kayouba.sharevault.security.JwtProperties;
import pro.kayouba.sharevault.security.JwtService;
import pro.kayouba.sharevault.security.SecurityConfig;
import pro.kayouba.sharevault.service.AuthService;
import pro.kayouba.sharevault.service.EmailAlreadyUsedException;
import pro.kayouba.sharevault.web.dto.UserMapperImpl;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtService.class, ClockConfig.class, UserMapperImpl.class})
@EnableConfigurationProperties(JwtProperties.class)
class AuthControllerTest {

    private static final AppUser ALICE = new AppUser("alice@example.com", "bcrypt-hash", "Alice", Role.USER,
            Instant.parse("2026-11-30T12:00:00Z"));
    private static final String VALID_REGISTRATION = """
            {"email": "alice@example.com", "password": "correct-horse-battery", "displayName": "Alice"}""";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JwtService jwtService;
    @MockitoBean
    private AuthService authService;

    @Test
    void registerReturnsCreatedUserWithoutPasswordHash() throws Exception {
        when(authService.register(any(), any(), any())).thenReturn(ALICE);

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(VALID_REGISTRATION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void registerRejectsInvalidInputWithFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "not-an-email", "password": "short", "displayName": "Alice"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void registerWithUsedEmailReturnsConflict() throws Exception {
        when(authService.register(any(), any(), any())).thenThrow(new EmailAlreadyUsedException());

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(VALID_REGISTRATION))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void loginReturnsBearerToken() throws Exception {
        when(authService.login("alice@example.com", "pw")).thenReturn(jwtService.issue(ALICE));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "alice@example.com", "password": "pw"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void loginWithBadCredentialsReturnsUnauthorizedProblem() throws Exception {
        when(authService.login(any(), any())).thenThrow(new BadCredentialsException("interne"));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "alice@example.com", "password": "wrong"}"""))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Identifiants invalides"));
    }

    @Test
    void meWithoutTokenIsUnauthorized() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void meWithForgedTokenIsUnauthorized() throws Exception {
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer forged.token.value"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meWithIssuedTokenReturnsCurrentUser() throws Exception {
        when(authService.currentUser(ALICE.getId())).thenReturn(ALICE);
        String token = jwtService.issue(ALICE).token();

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ALICE.getId().toString()))
                .andExpect(jsonPath("$.displayName").value("Alice"));
    }
}
