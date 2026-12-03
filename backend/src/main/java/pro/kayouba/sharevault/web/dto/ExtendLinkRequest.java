package pro.kayouba.sharevault.web.dto;

import jakarta.validation.constraints.Positive;
import java.time.Instant;

/**
 * Champs absents ou nuls : valeur inchangée. Au moins un des deux est exigé par le service.
 */
public record ExtendLinkRequest(Instant expiresAt, @Positive Integer maxViews) {
}
