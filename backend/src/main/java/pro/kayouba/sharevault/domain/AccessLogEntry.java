package pro.kayouba.sharevault.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "access_log")
public class AccessLogEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "share_link_id")
    private UUID shareLinkId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AccessOutcome outcome;

    @Column(name = "ip_hash", nullable = false, length = 64)
    private String ipHash;

    @Column(name = "user_agent")
    private String userAgent;

    @Column(name = "previous_hash", nullable = false, length = 64)
    private String previousHash;

    @Column(name = "entry_hash", nullable = false, length = 64)
    private String entryHash;

    protected AccessLogEntry() {
    }

    public AccessLogEntry(UUID shareLinkId, Instant occurredAt, AccessOutcome outcome, String ipHash,
                          String userAgent, String previousHash, String entryHash) {
        this.shareLinkId = shareLinkId;
        this.occurredAt = occurredAt;
        this.outcome = outcome;
        this.ipHash = ipHash;
        this.userAgent = userAgent;
        this.previousHash = previousHash;
        this.entryHash = entryHash;
    }

    public Long getId() {
        return id;
    }

    public UUID getShareLinkId() {
        return shareLinkId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public AccessOutcome getOutcome() {
        return outcome;
    }

    public String getIpHash() {
        return ipHash;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public String getPreviousHash() {
        return previousHash;
    }

    public String getEntryHash() {
        return entryHash;
    }
}
