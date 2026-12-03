package pro.kayouba.sharevault.service;

import java.time.Clock;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import pro.kayouba.sharevault.domain.AccessOutcome;

/**
 * Applique les règles d'accès dans l'ordre strict de la spécification ; le premier échec l'emporte.
 * Ne consomme pas de consultation : l'incrément atomique reste à la charge de l'appelant.
 */
@Component
public class AccessEvaluator {

    private final Clock clock;
    private final PasswordEncoder passwordEncoder;

    public AccessEvaluator(Clock clock, PasswordEncoder passwordEncoder) {
        this.clock = clock;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * @param link             état du lien, ou {@code null} si le token ne correspond à aucun lien
     * @param providedPassword mot de passe saisi, ou {@code null} s'il n'a pas été fourni
     */
    public AccessOutcome evaluate(LinkSnapshot link, String providedPassword) {
        if (link == null) {
            return AccessOutcome.NOT_FOUND;
        }
        if (link.revoked()) {
            return AccessOutcome.REVOKED;
        }
        if (isExpired(link)) {
            return AccessOutcome.EXPIRED;
        }
        if (link.maxViews() != null && link.viewCount() >= link.maxViews()) {
            return AccessOutcome.QUOTA_EXCEEDED;
        }
        if (link.passwordHash() != null && !passwordMatches(providedPassword, link.passwordHash())) {
            return AccessOutcome.BAD_PASSWORD;
        }
        return AccessOutcome.GRANTED;
    }

    private boolean isExpired(LinkSnapshot link) {
        return link.expiresAt() != null && !Instant.now(clock).isBefore(link.expiresAt());
    }

    private boolean passwordMatches(String providedPassword, String passwordHash) {
        return providedPassword != null && passwordEncoder.matches(providedPassword, passwordHash);
    }
}
