package pro.kayouba.sharevault.service;

import java.time.Instant;
import pro.kayouba.sharevault.domain.ShareLink;

/**
 * État d'un lien au moment de l'évaluation, détaché de JPA pour que {@link AccessEvaluator} reste une logique pure.
 */
public record LinkSnapshot(boolean revoked, Instant expiresAt, Integer maxViews, int viewCount, String passwordHash) {

    public static LinkSnapshot of(ShareLink link) {
        return new LinkSnapshot(link.isRevoked(), link.getExpiresAt(), link.getMaxViews(), link.getViewCount(),
                link.getPasswordHash());
    }
}
