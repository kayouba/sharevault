package pro.kayouba.sharevault.web.dto;

import java.time.Instant;
import java.util.UUID;

public record ShareLinkResponse(UUID id, UUID documentId, String token, Instant expiresAt, Integer maxViews,
                                int viewCount, boolean passwordProtected, Instant revokedAt, Instant createdAt,
                                Instant updatedAt) {
}
