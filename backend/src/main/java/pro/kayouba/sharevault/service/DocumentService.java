package pro.kayouba.sharevault.service;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pro.kayouba.sharevault.domain.Document;
import pro.kayouba.sharevault.repository.AppUserRepository;
import pro.kayouba.sharevault.repository.DocumentRepository;
import pro.kayouba.sharevault.repository.ShareLinkRepository;

@Service
public class DocumentService {

    private static final int MAX_FILENAME_LENGTH = 255;
    private static final String DEFAULT_FILENAME = "document";

    private final DocumentRepository documents;
    private final ShareLinkRepository links;
    private final AppUserRepository users;
    private final StorageService storage;
    private final FileTypeDetector typeDetector;
    private final Clock clock;

    public DocumentService(DocumentRepository documents, ShareLinkRepository links, AppUserRepository users,
                           StorageService storage, FileTypeDetector typeDetector, Clock clock) {
        this.documents = documents;
        this.links = links;
        this.users = users;
        this.storage = storage;
        this.typeDetector = typeDetector;
        this.clock = clock;
    }

    @Transactional
    public Document upload(UUID ownerId, String originalFilename, String declaredType, InputStream content) {
        BufferedInputStream buffered = new BufferedInputStream(content, FileTypeDetector.HEADER_SIZE);
        String contentType = typeDetector.detect(readHeader(buffered), declaredType)
                .orElseThrow(() -> new InvalidFileException("Type de fichier non autorisé"));
        StoredFile stored = storage.store(buffered);
        return documents.save(new Document(users.getReferenceById(ownerId), safeFilename(originalFilename),
                contentType, stored.sizeBytes(), stored.storageKey(), stored.checksumSha256(), Instant.now(clock)));
    }

    @Transactional(readOnly = true)
    public Page<Document> list(UUID ownerId, Pageable pageable) {
        return documents.findByOwnerIdAndDeletedAtIsNull(ownerId, pageable);
    }

    /**
     * @throws ResourceNotFoundException  si le document n'existe pas ou a été supprimé
     * @throws ResourceForbiddenException si le document appartient à un autre utilisateur
     */
    @Transactional(readOnly = true)
    public Document get(UUID userId, UUID documentId) {
        Document document = documents.findByIdAndDeletedAtIsNull(documentId)
                .orElseThrow(ResourceNotFoundException::new);
        if (!document.getOwner().getId().equals(userId)) {
            throw new ResourceForbiddenException();
        }
        return document;
    }

    @Transactional
    public void delete(UUID userId, UUID documentId) {
        Instant now = Instant.now(clock);
        get(userId, documentId).markDeleted(now);
        links.revokeActiveByDocumentId(documentId, now);
    }

    /**
     * Lit l'en-tête puis rembobine le flux, pour que le stockage reçoive le fichier complet.
     */
    private static byte[] readHeader(BufferedInputStream stream) {
        try {
            stream.mark(FileTypeDetector.HEADER_SIZE);
            byte[] header = stream.readNBytes(FileTypeDetector.HEADER_SIZE);
            stream.reset();
            return header;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String safeFilename(String originalFilename) {
        if (originalFilename == null) {
            return DEFAULT_FILENAME;
        }
        int lastSeparator = Math.max(originalFilename.lastIndexOf('/'), originalFilename.lastIndexOf('\\'));
        String name = originalFilename.substring(lastSeparator + 1).replaceAll("\\p{Cntrl}", "").trim();
        if (name.isEmpty()) {
            return DEFAULT_FILENAME;
        }
        return name.length() > MAX_FILENAME_LENGTH ? name.substring(0, MAX_FILENAME_LENGTH) : name;
    }
}
