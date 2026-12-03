package pro.kayouba.sharevault.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Role;

class JwtServiceTest {

    private static final String SECRET = "test-jwt-secret-with-at-least-32-bytes!!";
    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    private static final AppUser USER = new AppUser("a@test.local", "h", "Alice", Role.USER, NOW);

    private static JwtService service(String secret, String issuer, Instant now) {
        return new JwtService(new JwtProperties(secret, issuer, Duration.ofHours(1)),
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private final JwtService jwtService = service(SECRET, "sharevault", NOW);

    @Test
    void issuedTokenCarriesIdentityRoleAndExpiry() {
        IssuedToken issued = jwtService.issue(USER);

        Jwt jwt = jwtService.decoder().decode(issued.token());
        assertThat(jwt.getSubject()).isEqualTo(USER.getId().toString());
        assertThat(jwt.getClaimAsString("role")).isEqualTo("USER");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("sharevault");
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofHours(1)));
        assertThat(issued.expiresAt()).isEqualTo(jwt.getExpiresAt());
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        String forged = service("another-secret-with-at-least-32-bytes!!!", "sharevault", NOW).issue(USER).token();

        assertThatThrownBy(() -> jwtService.decoder().decode(forged)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsExpiredToken() {
        String token = jwtService.issue(USER).token();
        JwtService later = service(SECRET, "sharevault", NOW.plus(Duration.ofHours(2)));

        assertThatThrownBy(() -> later.decoder().decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokenFromAnotherIssuer() {
        String token = service(SECRET, "someone-else", NOW).issue(USER).token();

        assertThatThrownBy(() -> jwtService.decoder().decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsSecretShorterThan32Bytes() {
        assertThatThrownBy(() -> new JwtProperties("too-short", "sharevault", Duration.ofHours(1)))
                .isInstanceOf(IllegalStateException.class);
    }
}
