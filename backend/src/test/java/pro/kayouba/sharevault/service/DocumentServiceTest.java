package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Document;
import pro.kayouba.sharevault.domain.Role;
import pro.kayouba.sharevault.repository.AppUserRepository;
import pro.kayouba.sharevault.repository.DocumentRepository;
import pro.kayouba.sharevault.repository.ShareLinkRepository;

class DocumentServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");
    private static final byte[] PDF_CONTENT = "%PDF-1.7\ncontenu".getBytes(StandardCharsets.US_ASCII);

    private final DocumentRepository documents = mock(DocumentRepository.class);
    private final ShareLinkRepository links = mock(ShareLinkRepository.class);
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final StorageService storage = mock(StorageService.class);
    private final AppUser owner = new AppUser("owner@test.local", "h", "Owner", Role.USER, NOW);
    private final AppUser stranger = new AppUser("stranger@test.local", "h", "Stranger", Role.USER, NOW);
    private final AtomicReference<byte[]> storedBytes = new AtomicReference<>();

    private final DocumentService service = new DocumentService(documents, links, users, storage,
            new FileTypeDetector(), Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(users.getReferenceById(owner.getId())).thenReturn(owner);
        when(documents.save(any(Document.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(storage.store(any())).thenAnswer(invocation -> {
            storedBytes.set(invocation.<InputStream>getArgument(0).readAllBytes());
            return new StoredFile("k".repeat(43), storedBytes.get().length, "sha");
        });
    }

    private Document ownedDocument() {
        return new Document(owner, "a.pdf", "application/pdf", 10, "k".repeat(43), "sha", NOW);
    }

    @Test
    void uploadStoresTheWholeStreamWithDetectedTypeAndSafeFilename() {
        Document document = service.upload(owner.getId(), "../../secret/rapport.pdf", "application/octet-stream",
                new ByteArrayInputStream(PDF_CONTENT));

        assertThat(storedBytes.get()).isEqualTo(PDF_CONTENT);
        assertThat(document.getContentType()).isEqualTo("application/pdf");
        assertThat(document.getOriginalFilename()).isEqualTo("rapport.pdf");
        assertThat(document.getSizeBytes()).isEqualTo(PDF_CONTENT.length);
        assertThat(document.getOwner()).isEqualTo(owner);
    }

    @Test
    void uploadRejectsDisallowedTypeBeforeWritingAnything() {
        byte[] executable = {'M', 'Z', (byte) 0x90, 0};

        assertThatThrownBy(() -> service.upload(owner.getId(), "a.pdf", "application/pdf",
                new ByteArrayInputStream(executable))).isInstanceOf(InvalidFileException.class);
        verifyNoInteractions(storage);
    }

    @Test
    void getReturnsOwnedDocument() {
        Document document = ownedDocument();
        when(documents.findByIdAndDeletedAtIsNull(document.getId())).thenReturn(Optional.of(document));

        assertThat(service.get(owner.getId(), document.getId())).isSameAs(document);
    }

    @Test
    void getRefusesAnotherUsersDocument() {
        Document document = ownedDocument();
        when(documents.findByIdAndDeletedAtIsNull(document.getId())).thenReturn(Optional.of(document));

        assertThatThrownBy(() -> service.get(stranger.getId(), document.getId()))
                .isInstanceOf(ResourceForbiddenException.class);
    }

    @Test
    void getFailsForMissingOrDeletedDocument() {
        assertThatThrownBy(() -> service.get(owner.getId(), UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteIsLogicalAndRevokesActiveLinks() {
        Document document = ownedDocument();
        when(documents.findByIdAndDeletedAtIsNull(document.getId())).thenReturn(Optional.of(document));

        service.delete(owner.getId(), document.getId());

        assertThat(document.getDeletedAt()).isEqualTo(NOW);
        verify(links).revokeActiveByDocumentId(document.getId(), NOW);
    }
}
