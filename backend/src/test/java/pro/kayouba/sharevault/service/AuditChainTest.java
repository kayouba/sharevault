package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import pro.kayouba.sharevault.domain.AccessLogEntry;
import pro.kayouba.sharevault.domain.AccessOutcome;

class AuditChainTest {

    private static final UUID LINK_ID = UUID.fromString("7f1c1a52-2f6e-4d4b-9a3e-0c5d8b2e9f10");
    private static final Instant T0 = Instant.parse("2026-11-30T12:00:00.123456Z");

    private static List<AccessLogEntry> chainOf(AccessOutcome... outcomes) {
        List<AccessLogEntry> entries = new ArrayList<>();
        String previous = AuditChain.GENESIS_HASH;
        for (int i = 0; i < outcomes.length; i++) {
            AccessLogEntry entry = entry(T0.plusSeconds(i), outcomes[i], previous);
            entries.add(entry);
            previous = entry.getEntryHash();
        }
        return entries;
    }

    private static AccessLogEntry entry(Instant occurredAt, AccessOutcome outcome, String previousHash) {
        String hash = AuditChain.hash(previousHash, LINK_ID, occurredAt, outcome, "ip-hash");
        return new AccessLogEntry(LINK_ID, occurredAt, outcome, "ip-hash", "agent", previousHash, hash);
    }

    private static AccessLogEntry withOutcome(AccessLogEntry original, AccessOutcome outcome) {
        return new AccessLogEntry(original.getShareLinkId(), original.getOccurredAt(), outcome,
                original.getIpHash(), original.getUserAgent(), original.getPreviousHash(), original.getEntryHash());
    }

    @Test
    void hashIsHexSha256() {
        String hash = AuditChain.hash(AuditChain.GENESIS_HASH, LINK_ID, T0, AccessOutcome.GRANTED, "ip-hash");
        assertThat(hash).matches("[0-9a-f]{64}");
    }

    @Test
    void hashIgnoresSubMicrosecondPrecisionThatPostgresCannotStore() {
        Instant withNanos = T0.plusNanos(789);
        assertThat(AuditChain.hash(AuditChain.GENESIS_HASH, LINK_ID, withNanos, AccessOutcome.GRANTED, "ip"))
                .isEqualTo(AuditChain.hash(AuditChain.GENESIS_HASH, LINK_ID, T0, AccessOutcome.GRANTED, "ip"));
    }

    @Test
    void fieldBoundariesAreUnambiguous() {
        assertThat(AuditChain.hash("ab", LINK_ID, T0, AccessOutcome.GRANTED, "c"))
                .isNotEqualTo(AuditChain.hash("a", LINK_ID, T0, AccessOutcome.GRANTED, "bc"));
    }

    @Test
    void emptyChainIsValid() {
        assertThat(AuditChain.verify(List.of())).isEqualTo(IntegrityReport.valid(0));
    }

    @Test
    void chainOfThreeEntriesVerifies() {
        List<AccessLogEntry> chain = chainOf(AccessOutcome.GRANTED, AccessOutcome.BAD_PASSWORD, AccessOutcome.GRANTED);
        assertThat(AuditChain.verify(chain)).isEqualTo(IntegrityReport.valid(3));
    }

    @Test
    void alteredIntermediateEntryIsDetectedAtItsPosition() {
        List<AccessLogEntry> chain = chainOf(AccessOutcome.GRANTED, AccessOutcome.BAD_PASSWORD, AccessOutcome.GRANTED);
        chain.set(1, withOutcome(chain.get(1), AccessOutcome.GRANTED));

        assertThat(AuditChain.verify(chain)).isEqualTo(IntegrityReport.brokenAt(1));
    }

    @Test
    void deletedIntermediateEntryIsDetectedOnTheFollowingOne() {
        List<AccessLogEntry> chain = chainOf(AccessOutcome.GRANTED, AccessOutcome.BAD_PASSWORD, AccessOutcome.GRANTED);
        chain.remove(1);

        assertThat(AuditChain.verify(chain)).isEqualTo(IntegrityReport.brokenAt(1));
    }

    @Test
    void rehashedAlteredEntryBreaksTheLinkWithTheNextOne() {
        List<AccessLogEntry> chain = chainOf(AccessOutcome.GRANTED, AccessOutcome.BAD_PASSWORD, AccessOutcome.GRANTED);
        AccessLogEntry original = chain.get(1);
        chain.set(1, entry(original.getOccurredAt(), AccessOutcome.GRANTED, original.getPreviousHash()));

        assertThat(AuditChain.verify(chain)).isEqualTo(IntegrityReport.brokenAt(2));
    }

    @Test
    void chainMustStartFromGenesis() {
        List<AccessLogEntry> chain = chainOf(AccessOutcome.GRANTED, AccessOutcome.GRANTED);
        chain.remove(0);

        assertThat(AuditChain.verify(chain)).isEqualTo(IntegrityReport.brokenAt(0));
    }
}
