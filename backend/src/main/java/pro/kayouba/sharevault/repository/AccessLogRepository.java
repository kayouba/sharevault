package pro.kayouba.sharevault.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pro.kayouba.sharevault.domain.AccessLogEntry;

public interface AccessLogRepository extends JpaRepository<AccessLogEntry, Long> {

    List<AccessLogEntry> findByShareLinkIdOrderByIdAsc(UUID shareLinkId);

    Optional<AccessLogEntry> findTopByShareLinkIdOrderByIdDesc(UUID shareLinkId);

    /**
     * Verrou consultatif PostgreSQL libéré automatiquement à la fin de la transaction courante.
     */
    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(:key)) AS locked", nativeQuery = true)
    int lockChain(@Param("key") long key);
}
