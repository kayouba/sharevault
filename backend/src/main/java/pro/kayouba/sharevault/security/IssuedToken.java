package pro.kayouba.sharevault.security;

import java.time.Instant;

public record IssuedToken(String token, Instant expiresAt) {
}
