package pro.kayouba.sharevault.web.dto;

import java.time.Instant;
import pro.kayouba.sharevault.security.IssuedToken;

public record TokenResponse(String accessToken, String tokenType, Instant expiresAt) {

    public static TokenResponse bearer(IssuedToken token) {
        return new TokenResponse(token.token(), "Bearer", token.expiresAt());
    }
}
