package pro.kayouba.sharevault.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pro.kayouba.sharevault.domain.ShareLink;

public interface ShareLinkRepository extends JpaRepository<ShareLink, UUID> {

    Optional<ShareLink> findByToken(String token);

    List<ShareLink> findByDocumentIdOrderByCreatedAtDesc(UUID documentId);

    /**
     * Verrou de ligne (SELECT ... FOR UPDATE) : la vérification des règles et la modification forment un tout,
     * et un téléchargement concurrent attend la fin de la transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM ShareLink l WHERE l.id = :id")
    Optional<ShareLink> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Consomme une consultation si, et seulement si, le lien est encore utilisable à l'instant {@code now}.
     * Retourne 1 si la consultation est accordée, 0 sinon. Doit être appelé dans une transaction.
     * Le contexte de persistance est vidé ensuite, pour qu'une relecture du lien reflète l'état réel en base.
     */
    @Modifying(clearAutomatically = true)
    @Query(value = """
            UPDATE share_link
               SET view_count = view_count + 1
             WHERE id = :id
               AND revoked_at IS NULL
               AND (expires_at IS NULL OR expires_at > :now)
               AND (max_views IS NULL OR view_count < max_views)
            """, nativeQuery = true)
    int incrementViewCountIfAllowed(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE ShareLink l SET l.revokedAt = :now WHERE l.document.id = :documentId AND l.revokedAt IS NULL")
    int revokeActiveByDocumentId(@Param("documentId") UUID documentId, @Param("now") Instant now);
}
