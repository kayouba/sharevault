package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Role;
import pro.kayouba.sharevault.repository.AppUserRepository;
import pro.kayouba.sharevault.security.IssuedToken;
import pro.kayouba.sharevault.security.JwtProperties;
import pro.kayouba.sharevault.security.JwtService;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final JwtService jwtService = new JwtService(
            new JwtProperties("test-jwt-secret-with-at-least-32-bytes!!", "sharevault", Duration.ofHours(1)), CLOCK);
    private AuthService authService;

    @BeforeEach
    void setUp() {
        when(encoder.encode(any())).thenReturn("hashed");
        when(users.save(any(AppUser.class))).thenAnswer(invocation -> invocation.getArgument(0));
        authService = new AuthService(users, encoder, jwtService, CLOCK);
    }

    @Test
    void registerNormalizesEmailAndHashesPassword() {
        AppUser user = authService.register("  Alice@Example.COM ", "pw-long-enough", "Alice");

        assertThat(user.getEmail()).isEqualTo("alice@example.com");
        assertThat(user.getPasswordHash()).isEqualTo("hashed");
        assertThat(user.getRole()).isEqualTo(Role.USER);
        assertThat(user.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void registerRejectsAlreadyUsedEmail() {
        when(users.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register("Alice@example.com", "pw-long-enough", "Alice"))
                .isInstanceOf(EmailAlreadyUsedException.class);
        verify(users, never()).save(any());
    }

    @Test
    void loginWithValidCredentialsIssuesToken() {
        AppUser alice = new AppUser("alice@example.com", "hashed", "Alice", Role.USER, NOW);
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(encoder.matches("pw", "hashed")).thenReturn(true);

        IssuedToken token = authService.login("ALICE@example.com", "pw");

        assertThat(jwtService.decoder().decode(token.token()).getSubject()).isEqualTo(alice.getId().toString());
    }

    @Test
    void loginWithWrongPasswordFails() {
        AppUser alice = new AppUser("alice@example.com", "hashed", "Alice", Role.USER, NOW);
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));

        assertThatThrownBy(() -> authService.login("alice@example.com", "wrong"))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void loginWithUnknownEmailFailsTheSameWayAndStillChecksAPassword() {
        when(users.findByEmail(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login("ghost@example.com", "pw"))
                .isInstanceOf(BadCredentialsException.class);
        verify(encoder).matches(eq("pw"), any());
    }

    @Test
    void currentUserFailsWhenAccountNoLongerExists() {
        when(users.findById(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.currentUser(UUID.randomUUID()))
                .isInstanceOf(BadCredentialsException.class);
    }
}
