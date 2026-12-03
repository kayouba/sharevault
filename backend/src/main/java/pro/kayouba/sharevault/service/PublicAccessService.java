package pro.kayouba.sharevault.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pro.kayouba.sharevault.domain.AccessOutcome;
import pro.kayouba.sharevault.domain.Document;
import pro.kayouba.sharevault.domain.ShareLink;
import pro.kayouba.sharevault.repository.ShareLinkRepository;

/**
 * Accès anonyme à un document par le token d'un lien. Ne lève pas d'exception sur un refus : le refus doit être
 * journalisé, donc la transaction doit être validée. La traduction en réponse HTTP revient au contrôleur.
 */
@Service
public class PublicAccessService {

    private final ShareLinkRepository links;
    private final AccessEvaluator evaluator;
    private final AuditService audit;
    private final Clock clock;

    public PublicAccessService(ShareLinkRepository links, AccessEvaluator evaluator, AuditService audit, Clock clock) {
        this.links = links;
        this.evaluator = evaluator;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Consulte les métadonnées sans consommer de vue. Un lien protégé ne révèle rien avant le mot de passe.
     * Seuls les refus sont journalisés : un aperçu accordé n'est pas un accès au contenu.
     */
    @Transactional
    public AccessResult preview(String token, String clientIp, String userAgent) {
        Optional<ShareLink> link = links.findByToken(token);
        AccessOutcome outcome = evaluator.evaluate(link.map(LinkSnapshot::of).orElse(null), null);
        if (outcome == AccessOutcome.GRANTED) {
            return AccessResult.granted(sharedFile(link.get()));
        }
        if (outcome != AccessOutcome.BAD_PASSWORD) {
            audit.record(link.map(ShareLink::getId).orElse(null), outcome, clientIp, userAgent);
        }
        return AccessResult.refused(outcome);
    }

    @Transactional
    public AccessResult download(String token, String password, String clientIp, String userAgent) {
        Optional<ShareLink> link = links.findByToken(token);
        UUID linkId = link.map(ShareLink::getId).orElse(null);
        AccessOutcome outcome = evaluator.evaluate(link.map(LinkSnapshot::of).orElse(null), password);

        SharedFile file = null;
        if (outcome == AccessOutcome.GRANTED) {
            file = sharedFile(link.get());
            if (links.incrementViewCountIfAllowed(linkId, Instant.now(clock)) == 0) {
                outcome = reasonForLostRace(linkId, password);
                file = null;
            }
        }
        audit.record(linkId, outcome, clientIp, userAgent);
        return outcome == AccessOutcome.GRANTED ? AccessResult.granted(file) : AccessResult.refused(outcome);
    }

    /**
     * Une requête concurrente a consommé la dernière vue, révoqué le lien ou franchi l'expiration entre
     * l'évaluation et l'incrément : on réévalue sur l'état relu en base pour journaliser le vrai motif.
     */
    private AccessOutcome reasonForLostRace(UUID linkId, String password) {
        AccessOutcome fresh = links.findById(linkId)
                .map(reloaded -> evaluator.evaluate(LinkSnapshot.of(reloaded), password))
                .orElse(AccessOutcome.NOT_FOUND);
        return fresh == AccessOutcome.GRANTED ? AccessOutcome.QUOTA_EXCEEDED : fresh;
    }

    private static SharedFile sharedFile(ShareLink link) {
        Document document = link.getDocument();
        return new SharedFile(document.getStorageKey(), document.getOriginalFilename(), document.getContentType(),
                document.getSizeBytes());
    }
}
