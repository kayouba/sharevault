package pro.kayouba.sharevault.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import pro.kayouba.sharevault.domain.Document;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    Optional<Document> findByIdAndDeletedAtIsNull(UUID id);

    Page<Document> findByOwnerIdAndDeletedAtIsNull(UUID ownerId, Pageable pageable);
}
