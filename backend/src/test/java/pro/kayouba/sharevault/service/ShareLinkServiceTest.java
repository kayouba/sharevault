package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Document;
import pro.kayouba.sharevault.domain.Role;
import pro.kayouba.sharevault.domain.ShareLink;
import pro.kayouba.sharevault.repository.AccessLogRepository;
import pro.kayouba.sharevault.repository.ShareLinkRepository;

class ShareLinkServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");

    private final ShareLinkRepository links = mock(ShareLinkRepository.class);
    private final AccessLogRepository accessLog = mock(AccessLogRepository.class);
    private final DocumentService documentService = mock(DocumentService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final TokenGenerator tokenGenerator = mock(TokenGenerator.class);

    private final AppUser owner = new AppUser("owner@test.local", "h", "Owner", Role.USER, NOW);
    private final AppUser stranger = new AppUser("stranger@test.local", "h", "Stranger", Role.USER, NOW);
    private final Document document = new Document(owner, "a.pdf", "application/pdf", 10, "k".repeat(43), "s", NOW);

    private final ShareLinkService service = new ShareLinkService(links, accessLog, documentService, auditService,
            encoder, tokenGenerator, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(documentService.get(owner.getId(), document.getId())).thenReturn(document);
        when(documentService.get(stranger.getId(), document.getId())).thenThrow(new ResourceForbiddenException());
        when(links.save(any(ShareLink.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(tokenGenerator.generate()).thenReturn("t".repeat(43));
        when(encoder.encode("link-password")).thenReturn("bcrypt-hash");
    }

    private ShareLink existingLink() {
        ShareLink link = new ShareLink(document, owner, "t".repeat(43), null, null, null, NOW);
        when(links.findById(link.getId())).thenReturn(Optional.of(link));
        return link;
    }

    @Test
    void createGeneratesTokenAndHashesPassword() {
        ShareLink link = service.create(owner.getId(), document.getId(), NOW.plusSeconds(3600), 3, "link-password");

        assertThat(link.getToken()).isEqualTo("t".repeat(43));
        assertThat(link.getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(link.getMaxViews()).isEqualTo(3);
        assertThat(link.getCreatedBy()).isEqualTo(owner);
        assertThat(link.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void createWithoutPasswordStoresNoHash() {
        ShareLink link = service.create(owner.getId(), document.getId(), null, null, "  ");

        assertThat(link.isPasswordProtected()).isFalse();
        verify(encoder, never()).encode(any());
    }

    @Test
    void createRejectsExpirationNotInTheFuture() {
        assertThatThrownBy(() -> service.create(owner.getId(), document.getId(), NOW, null, null))
                .isInstanceOf(InvalidLinkSettingsException.class);
    }

    @Test
    void createRejectsNonPositiveQuota() {
        assertThatThrownBy(() -> service.create(owner.getId(), document.getId(), null, 0, null))
                .isInstanceOf(InvalidLinkSettingsException.class);
    }

    @Test
    void createOnAnotherUsersDocumentIsForbidden() {
        assertThatThrownBy(() -> service.create(stranger.getId(), document.getId(), null, null, null))
                .isInstanceOf(ResourceForbiddenException.class);
        verify(links, never()).save(any());
    }

    @Test
    void revokeSetsRevocationDateOnOwnedLink() {
        ShareLink link = existingLink();

        assertThat(service.revoke(owner.getId(), link.getId()).getRevokedAt()).isEqualTo(NOW);
    }

    @Test
    void revokeOfAnotherUsersLinkIsForbidden() {
        ShareLink link = existingLink();

        assertThatThrownBy(() -> service.revoke(stranger.getId(), link.getId()))
                .isInstanceOf(ResourceForbiddenException.class);
        assertThat(link.isRevoked()).isFalse();
    }

    @Test
    void revokeOfUnknownLinkIsNotFound() {
        assertThatThrownBy(() -> service.revoke(owner.getId(), UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void accessLogOfAnotherUsersLinkIsForbidden() {
        ShareLink link = existingLink();

        assertThatThrownBy(() -> service.accessLog(stranger.getId(), link.getId()))
                .isInstanceOf(ResourceForbiddenException.class);
        verify(accessLog, never()).findByShareLinkIdOrderByIdAsc(any());
    }

    @Test
    void auditIntegrityDelegatesToAuditServiceForOwnedLink() {
        ShareLink link = existingLink();
        when(auditService.verify(link.getId())).thenReturn(IntegrityReport.valid(2));

        assertThat(service.auditIntegrity(owner.getId(), link.getId())).isEqualTo(IntegrityReport.valid(2));
    }

    private ShareLink lockedLink(Instant expiresAt, Integer maxViews) {
        ShareLink link = new ShareLink(document, owner, "t".repeat(43), expiresAt, maxViews, null,
                NOW.minusSeconds(86_400));
        when(links.findByIdForUpdate(link.getId())).thenReturn(Optional.of(link));
        return link;
    }

    @Test
    void extendPushesExpirationAndQuotaAndRecordsTheChange() {
        ShareLink link = lockedLink(NOW.plusSeconds(3600), 3);

        service.extend(owner.getId(), link.getId(), NOW.plusSeconds(7200), 5);

        assertThat(link.getExpiresAt()).isEqualTo(NOW.plusSeconds(7200));
        assertThat(link.getMaxViews()).isEqualTo(5);
        assertThat(link.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void extendCanReviveAnExpiredLinkWithTheSameUrl() {
        ShareLink link = lockedLink(NOW.minusSeconds(60), null);

        service.extend(owner.getId(), link.getId(), NOW.plusSeconds(86_400), null);

        assertThat(link.getExpiresAt()).isEqualTo(NOW.plusSeconds(86_400));
        assertThat(link.getMaxViews()).isNull();
    }

    @Test
    void extendRefusesARevokedLink() {
        ShareLink link = lockedLink(NOW.plusSeconds(3600), null);
        link.revoke(NOW.minusSeconds(30));

        assertThatThrownBy(() -> service.extend(owner.getId(), link.getId(), NOW.plusSeconds(7200), null))
                .isInstanceOf(LinkStateConflictException.class);
        assertThat(link.getExpiresAt()).isEqualTo(NOW.plusSeconds(3600));
    }

    @Test
    void extendOnlyMovesTheExpirationForwardAndIntoTheFuture() {
        ShareLink link = lockedLink(NOW.plusSeconds(3600), null);

        assertThatThrownBy(() -> service.extend(owner.getId(), link.getId(), NOW.plusSeconds(1800), null))
                .isInstanceOf(InvalidLinkSettingsException.class);
        ShareLink expired = lockedLink(NOW.minusSeconds(3600), null);
        assertThatThrownBy(() -> service.extend(owner.getId(), expired.getId(), NOW, null))
                .isInstanceOf(InvalidLinkSettingsException.class);
    }

    @Test
    void extendOnlyRaisesTheQuota() {
        ShareLink link = lockedLink(null, 3);

        assertThatThrownBy(() -> service.extend(owner.getId(), link.getId(), null, 3))
                .isInstanceOf(InvalidLinkSettingsException.class);
        assertThat(link.getMaxViews()).isEqualTo(3);
    }

    @Test
    void extendCannotAddALimitToAnUnlimitedLink() {
        ShareLink link = lockedLink(null, null);

        assertThatThrownBy(() -> service.extend(owner.getId(), link.getId(), NOW.plusSeconds(60), null))
                .isInstanceOf(InvalidLinkSettingsException.class);
        assertThatThrownBy(() -> service.extend(owner.getId(), link.getId(), null, 10))
                .isInstanceOf(InvalidLinkSettingsException.class);
    }

    @Test
    void extendRequiresAtLeastOneChange() {
        ShareLink link = lockedLink(NOW.plusSeconds(3600), 3);

        assertThatThrownBy(() -> service.extend(owner.getId(), link.getId(), null, null))
                .isInstanceOf(InvalidLinkSettingsException.class);
    }

    @Test
    void extendOfAnotherUsersLinkIsForbidden() {
        ShareLink link = lockedLink(NOW.plusSeconds(3600), 3);

        assertThatThrownBy(() -> service.extend(stranger.getId(), link.getId(), null, 10))
                .isInstanceOf(ResourceForbiddenException.class);
        assertThat(link.getMaxViews()).isEqualTo(3);
    }

    @Test
    void restoreUndoesARecentRevocation() {
        ShareLink link = lockedLink(null, null);
        link.revoke(NOW.minus(ShareLinkService.RESTORE_WINDOW).plusSeconds(1));

        service.restore(owner.getId(), link.getId());

        assertThat(link.isRevoked()).isFalse();
        assertThat(link.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void restoreRefusesOnceTheWindowHasPassed() {
        ShareLink link = lockedLink(null, null);
        link.revoke(NOW.minus(ShareLinkService.RESTORE_WINDOW));

        assertThatThrownBy(() -> service.restore(owner.getId(), link.getId()))
                .isInstanceOf(LinkStateConflictException.class);
        assertThat(link.isRevoked()).isTrue();
    }

    @Test
    void restoreNeverReopensAccessToADeletedDocument() {
        ShareLink link = lockedLink(null, null);
        document.markDeleted(NOW.minusSeconds(10));
        link.revoke(NOW.minusSeconds(10));

        assertThatThrownBy(() -> service.restore(owner.getId(), link.getId()))
                .isInstanceOf(LinkStateConflictException.class);
        assertThat(link.isRevoked()).isTrue();
    }

    @Test
    void restoreRefusesALinkThatIsNotRevoked() {
        ShareLink link = lockedLink(null, null);

        assertThatThrownBy(() -> service.restore(owner.getId(), link.getId()))
                .isInstanceOf(LinkStateConflictException.class);
    }

    @Test
    void restoreOfAnotherUsersLinkIsForbidden() {
        ShareLink link = lockedLink(null, null);
        link.revoke(NOW.minusSeconds(10));

        assertThatThrownBy(() -> service.restore(stranger.getId(), link.getId()))
                .isInstanceOf(ResourceForbiddenException.class);
        assertThat(link.isRevoked()).isTrue();
    }
}
