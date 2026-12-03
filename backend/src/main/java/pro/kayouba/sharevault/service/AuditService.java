package pro.kayouba.sharevault.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pro.kayouba.sharevault.domain.AccessLogEntry;
import pro.kayouba.sharevault.domain.AccessOutcome;
import pro.kayouba.sharevault.repository.AccessLogRepository;

@Service
public class AuditService {

    private static final int USER_AGENT_MAX_LENGTH = 255;
    private static final String UNKNOWN_IP = "unknown";

    private final AccessLogRepository accessLog;
    private final IpHasher ipHasher;
    private final Clock clock;

    public AuditService(AccessLogRepository accessLog, IpHasher ipHasher, Clock clock) {
        this.accessLog = accessLog;
        this.ipHasher = ipHasher;
        this.clock = clock;
    }

    /**
     * Ajoute une entrée en fin de chaîne du lien. Pour un token inconnu ({@code shareLinkId} nul),
     * l'entrée est journalisée hors chaîne, à partir du hash d'origine.
     */
    @Transactional
    public AccessLogEntry record(UUID shareLinkId, AccessOutcome outcome, String clientIp, String userAgent) {
        Instant occurredAt = AuditChain.normalize(Instant.now(clock));
        String ipHash = ipHasher.hash(clientIp == null ? UNKNOWN_IP : clientIp);

        String previousHash = AuditChain.GENESIS_HASH;
        if (shareLinkId != null) {
            accessLog.lockChain(lockKey(shareLinkId));
            previousHash = accessLog.findTopByShareLinkIdOrderByIdDesc(shareLinkId)
                    .map(AccessLogEntry::getEntryHash)
                    .orElse(AuditChain.GENESIS_HASH);
        }

        String entryHash = AuditChain.hash(previousHash, shareLinkId, occurredAt, outcome, ipHash);
        return accessLog.save(new AccessLogEntry(shareLinkId, occurredAt, outcome, ipHash, truncate(userAgent),
                previousHash, entryHash));
    }

    @Transactional(readOnly = true)
    public IntegrityReport verify(UUID shareLinkId) {
        return AuditChain.verify(accessLog.findByShareLinkIdOrderByIdAsc(shareLinkId));
    }

    private static long lockKey(UUID shareLinkId) {
        return shareLinkId.getMostSignificantBits() ^ shareLinkId.getLeastSignificantBits();
    }

    private static String truncate(String userAgent) {
        if (userAgent == null || userAgent.length() <= USER_AGENT_MAX_LENGTH) {
            return userAgent;
        }
        return userAgent.substring(0, USER_AGENT_MAX_LENGTH);
    }
}
