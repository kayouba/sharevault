package pro.kayouba.sharevault.web.dto;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(UUID id, String email, String displayName, String role, Instant createdAt) {
}
