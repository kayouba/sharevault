package pro.kayouba.sharevault.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import pro.kayouba.sharevault.domain.AccessLogEntry;
import pro.kayouba.sharevault.domain.AccessOutcome;

/**
 * Calcul et vérification du chaînage de hash du journal d'accès, pour la chaîne d'un seul lien.
 */
public final class AuditChain {

    public static final String GENESIS_HASH = "0".repeat(64);

    private static final char SEPARATOR = '|';

    private AuditChain() {
    }

    /**
     * Les instants sont tronqués à la microseconde, la précision de {@code timestamptz} :
     * le hash recalculé depuis la base doit être identique à celui calculé avant l'insertion.
     */
    public static Instant normalize(Instant occurredAt) {
        return occurredAt.truncatedTo(ChronoUnit.MICROS);
    }

    public static String hash(String previousHash, UUID shareLinkId, Instant occurredAt, AccessOutcome outcome,
                              String ipHash) {
        String payload = previousHash + SEPARATOR + shareLinkId + SEPARATOR + normalize(occurredAt)
                + SEPARATOR + outcome.name() + SEPARATOR + ipHash;
        return sha256Hex(payload);
    }

    /**
     * @param entries entrées d'un même lien, triées par identifiant croissant
     */
    public static IntegrityReport verify(List<AccessLogEntry> entries) {
        String expectedPrevious = GENESIS_HASH;
        for (int i = 0; i < entries.size(); i++) {
            AccessLogEntry entry = entries.get(i);
            String recomputed = hash(entry.getPreviousHash(), entry.getShareLinkId(), entry.getOccurredAt(),
                    entry.getOutcome(), entry.getIpHash());
            if (!entry.getPreviousHash().equals(expectedPrevious) || !entry.getEntryHash().equals(recomputed)) {
                return IntegrityReport.brokenAt(i);
            }
            expectedPrevious = entry.getEntryHash();
        }
        return IntegrityReport.valid(entries.size());
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 est garanti par la plateforme Java", e);
        }
    }
}
