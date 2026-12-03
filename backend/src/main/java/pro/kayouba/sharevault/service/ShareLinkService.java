package pro.kayouba.sharevault.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pro.kayouba.sharevault.domain.AccessLogEntry;
import pro.kayouba.sharevault.domain.Document;
import pro.kayouba.sharevault.domain.ShareLink;
import pro.kayouba.sharevault.repository.AccessLogRepository;
import pro.kayouba.sharevault.repository.ShareLinkRepository;

/**
 * Gestion des liens de partage par le propriétaire du document. Chaque opération vérifie la propriété.
 */
@Service
public class ShareLinkService {

    /** Délai pendant lequel une révocation peut être annulée : le temps de corriger une erreur de clic. */
    public static final Duration RESTORE_WINDOW = Duration.ofMinutes(10);

    private final ShareLinkRepository links;
    private final AccessLogRepository accessLog;
    private final DocumentService documentService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;
    private final TokenGenerator tokenGenerator;
    private final Clock clock;

    public ShareLinkService(ShareLinkRepository links, AccessLogRepository accessLog, DocumentService documentService,
                            AuditService auditService, PasswordEncoder passwordEncoder,
                            TokenGenerator tokenGenerator, Clock clock) {
        this.links = links;
        this.accessLog = accessLog;
        this.documentService = documentService;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
        this.tokenGenerator = tokenGenerator;
        this.clock = clock;
    }

    /**
     * @param expiresAt date d'expiration strictement future, ou {@code null} pour un lien sans expiration
     * @param maxViews  quota strictement positif, ou {@code null} pour un lien sans quota
     * @param password  mot de passe du lien, ou {@code null} / vide pour un lien sans mot de passe
     */
    @Transactional
    public ShareLink create(UUID userId, UUID documentId, Instant expiresAt, Integer maxViews, String password) {
        Instant now = Instant.now(clock);
        if (expiresAt != null && !expiresAt.isAfter(now)) {
            throw new InvalidLinkSettingsException("La date d'expiration doit être dans le futur");
        }
        if (maxViews != null && maxViews <= 0) {
            throw new InvalidLinkSettingsException("Le quota de consultations doit être positif");
        }
        Document document = documentService.get(userId, documentId);
        String passwordHash = password == null || password.isBlank() ? null : passwordEncoder.encode(password);
        return links.save(new ShareLink(document, document.getOwner(), tokenGenerator.generate(), expiresAt,
                maxViews, passwordHash, now));
    }

    @Transactional(readOnly = true)
    public List<ShareLink> listForDocument(UUID userId, UUID documentId) {
        documentService.get(userId, documentId);
        return links.findByDocumentIdOrderByCreatedAtDesc(documentId);
    }

    @Transactional
    public ShareLink revoke(UUID userId, UUID linkId) {
        ShareLink link = findOwned(userId, linkId);
        link.revoke(Instant.now(clock));
        return link;
    }

    /**
     * Prolonge un lien, même expiré ou au quota atteint : la même URL redevient utilisable.
     *
     * @param newExpiresAt nouvelle date, future et postérieure à l'actuelle, ou {@code null} pour la garder
     * @param newMaxViews  nouveau quota, supérieur à l'actuel, ou {@code null} pour le garder
     */
    @Transactional
    public ShareLink extend(UUID userId, UUID linkId, Instant newExpiresAt, Integer newMaxViews) {
        if (newExpiresAt == null && newMaxViews == null) {
            throw new InvalidLinkSettingsException("Indiquez une nouvelle date d'expiration ou un nouveau quota");
        }
        ShareLink link = findOwnedForUpdate(userId, linkId);
        if (link.isRevoked()) {
            throw new LinkStateConflictException("Un lien révoqué ne peut pas être prolongé");
        }
        Instant now = Instant.now(clock);
        if (newExpiresAt != null) {
            if (link.getExpiresAt() == null) {
                throw new InvalidLinkSettingsException("Ce lien n'expire pas : il n'y a rien à prolonger");
            }
            if (!newExpiresAt.isAfter(now) || !newExpiresAt.isAfter(link.getExpiresAt())) {
                throw new InvalidLinkSettingsException(
                        "La nouvelle date doit être dans le futur et après l'expiration actuelle");
            }
        }
        if (newMaxViews != null) {
            if (link.getMaxViews() == null) {
                throw new InvalidLinkSettingsException("Ce lien n'a pas de quota : il n'y a rien à augmenter");
            }
            if (newMaxViews <= link.getMaxViews()) {
                throw new InvalidLinkSettingsException("Le nouveau quota doit dépasser le quota actuel");
            }
        }
        link.extend(newExpiresAt, newMaxViews, now);
        return link;
    }

    /**
     * Annule une révocation récente. Au-delà de {@link #RESTORE_WINDOW}, il faut créer un nouveau lien : une URL
     * révoquée parce qu'elle a fuité ne doit pas pouvoir être rouverte par erreur des jours plus tard.
     */
    @Transactional
    public ShareLink restore(UUID userId, UUID linkId) {
        ShareLink link = findOwnedForUpdate(userId, linkId);
        if (!link.isRevoked()) {
            throw new LinkStateConflictException("Ce lien n'est pas révoqué");
        }
        // La page publique ne contrôle pas la suppression du document : elle repose sur la révocation de ses liens.
        if (link.getDocument().isDeleted()) {
            throw new LinkStateConflictException(
                    "Le document a été supprimé : ses liens ne peuvent plus être rouverts");
        }
        Instant now = Instant.now(clock);
        if (!now.isBefore(link.getRevokedAt().plus(RESTORE_WINDOW))) {
            throw new LinkStateConflictException(
                    "La révocation date de plus de 10 minutes : créez un nouveau lien");
        }
        link.restore(now);
        return link;
    }

    @Transactional(readOnly = true)
    public List<AccessLogEntry> accessLog(UUID userId, UUID linkId) {
        findOwned(userId, linkId);
        return accessLog.findByShareLinkIdOrderByIdAsc(linkId);
    }

    @Transactional(readOnly = true)
    public IntegrityReport auditIntegrity(UUID userId, UUID linkId) {
        findOwned(userId, linkId);
        return auditService.verify(linkId);
    }

    private ShareLink findOwned(UUID userId, UUID linkId) {
        return checkOwner(userId, links.findById(linkId).orElseThrow(ResourceNotFoundException::new));
    }

    private ShareLink findOwnedForUpdate(UUID userId, UUID linkId) {
        return checkOwner(userId, links.findByIdForUpdate(linkId).orElseThrow(ResourceNotFoundException::new));
    }

    private static ShareLink checkOwner(UUID userId, ShareLink link) {
        if (!link.getDocument().getOwner().getId().equals(userId)) {
            throw new ResourceForbiddenException();
        }
        return link;
    }
}
