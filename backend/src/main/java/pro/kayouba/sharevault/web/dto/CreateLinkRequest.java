package pro.kayouba.sharevault.web.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Tous les champs sont optionnels : un lien sans contrainte est valide. L'expiration est contrôlée par le service,
 * qui s'appuie sur l'horloge injectée.
 */
public record CreateLinkRequest(Instant expiresAt,
                                @Positive Integer maxViews,
                                @Size(min = 8, max = 72) String password) {
}
