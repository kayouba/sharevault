package pro.kayouba.sharevault.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;

/**
 * {@code @DynamicUpdate} : un UPDATE ne réécrit que les colonnes modifiées. Sans lui, révoquer un lien chargé
 * avant une prolongation concurrente réécrirait l'ancienne date et l'ancien quota.
 */
@Entity
@DynamicUpdate
@Table(name = "share_link")
public class ShareLink {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false, updatable = false)
    private Document document;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false, updatable = false)
    private AppUser createdBy;

    @Column(nullable = false, unique = true, length = 64, updatable = false)
    private String token;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "max_views")
    private Integer maxViews;

    @Column(name = "view_count", nullable = false, insertable = false, updatable = false)
    private int viewCount;

    @Column(name = "password_hash", updatable = false)
    private String passwordHash;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    protected ShareLink() {
    }

    public ShareLink(Document document, AppUser createdBy, String token, Instant expiresAt,
                     Integer maxViews, String passwordHash, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.document = document;
        this.createdBy = createdBy;
        this.token = token;
        this.expiresAt = expiresAt;
        this.maxViews = maxViews;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }

    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }

    /**
     * Les règles (seulement vers plus tard ou plus de consultations) sont vérifiées par le service.
     */
    public void extend(Instant newExpiresAt, Integer newMaxViews, Instant now) {
        if (newExpiresAt != null) {
            expiresAt = newExpiresAt;
        }
        if (newMaxViews != null) {
            maxViews = newMaxViews;
        }
        updatedAt = now;
    }

    public void restore(Instant now) {
        revokedAt = null;
        updatedAt = now;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isPasswordProtected() {
        return passwordHash != null;
    }

    public UUID getId() {
        return id;
    }

    public Document getDocument() {
        return document;
    }

    public AppUser getCreatedBy() {
        return createdBy;
    }

    public String getToken() {
        return token;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Integer getMaxViews() {
        return maxViews;
    }

    public int getViewCount() {
        return viewCount;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
