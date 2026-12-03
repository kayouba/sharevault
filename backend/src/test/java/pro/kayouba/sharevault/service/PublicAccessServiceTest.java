package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import pro.kayouba.sharevault.domain.AccessOutcome;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Document;
import pro.kayouba.sharevault.domain.Role;
import pro.kayouba.sharevault.domain.ShareLink;
import pro.kayouba.sharevault.repository.ShareLinkRepository;

class PublicAccessServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final PasswordEncoder ENCODER = new BCryptPasswordEncoder(4);
    private static final String TOKEN = "t".repeat(43);
    private static final String IP = "203.0.113.7";

    private final ShareLinkRepository links = mock(ShareLinkRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private final PublicAccessService service = new PublicAccessService(links, new AccessEvaluator(CLOCK, ENCODER),
            audit, CLOCK);

    private final AppUser owner = new AppUser("owner@test.local", "h", "Owner", Role.USER, NOW);
    private final Document document = new Document(owner, "rapport.pdf", "application/pdf", 42, "k".repeat(43),
            "sha", NOW);

    private ShareLink existing(String passwordHash) {
        ShareLink link = new ShareLink(document, owner, TOKEN, null, null, passwordHash, NOW);
        when(links.findByToken(TOKEN)).thenReturn(Optional.of(link));
        when(links.findById(link.getId())).thenReturn(Optional.of(link));
        return link;
    }

    @Test
    void downloadOfUnknownTokenIsLoggedOutsideAnyChain() {
        AccessResult result = service.download(TOKEN, null, IP, "agent");

        assertThat(result.outcome()).isEqualTo(AccessOutcome.NOT_FOUND);
        assertThat(result.file()).isNull();
        verify(audit).record(null, AccessOutcome.NOT_FOUND, IP, "agent");
    }

    @Test
    void downloadOfRevokedLinkIsLoggedWithoutConsumingAView() {
        ShareLink link = existing(null);
        link.revoke(NOW.minusSeconds(1));

        assertThat(service.download(TOKEN, null, IP, "agent").outcome()).isEqualTo(AccessOutcome.REVOKED);
        verify(links, never()).incrementViewCountIfAllowed(any(), any());
        verify(audit).record(link.getId(), AccessOutcome.REVOKED, IP, "agent");
    }

    @Test
    void grantedDownloadConsumesAViewAndReturnsTheFile() {
        ShareLink link = existing(null);
        when(links.incrementViewCountIfAllowed(link.getId(), NOW)).thenReturn(1);

        AccessResult result = service.download(TOKEN, null, IP, "agent");

        assertThat(result.outcome()).isEqualTo(AccessOutcome.GRANTED);
        assertThat(result.file()).isEqualTo(new SharedFile("k".repeat(43), "rapport.pdf", "application/pdf", 42));
        verify(audit).record(link.getId(), AccessOutcome.GRANTED, IP, "agent");
    }

    @Test
    void lostRaceOnIncrementIsLoggedWithTheFreshReason() {
        ShareLink link = existing(null);
        when(links.incrementViewCountIfAllowed(link.getId(), NOW)).thenAnswer(invocation -> {
            link.revoke(NOW);
            return 0;
        });

        AccessResult result = service.download(TOKEN, null, IP, "agent");

        assertThat(result.outcome()).isEqualTo(AccessOutcome.REVOKED);
        assertThat(result.file()).isNull();
        verify(audit).record(link.getId(), AccessOutcome.REVOKED, IP, "agent");
    }

    @Test
    void wrongPasswordIsLoggedWithoutConsumingAView() {
        ShareLink link = existing(ENCODER.encode("link-password"));

        assertThat(service.download(TOKEN, "wrong", IP, "agent").outcome()).isEqualTo(AccessOutcome.BAD_PASSWORD);
        verify(links, never()).incrementViewCountIfAllowed(any(), any());
        verify(audit).record(link.getId(), AccessOutcome.BAD_PASSWORD, IP, "agent");
    }

    @Test
    void previewOfProtectedLinkRevealsNothingAndIsNotLogged() {
        existing(ENCODER.encode("link-password"));

        AccessResult result = service.preview(TOKEN, IP, "agent");

        assertThat(result.passwordRequired()).isTrue();
        assertThat(result.file()).isNull();
        verifyNoInteractions(audit);
    }

    @Test
    void previewOfOpenLinkReturnsMetadataWithoutConsumingOrLogging() {
        existing(null);

        AccessResult result = service.preview(TOKEN, IP, "agent");

        assertThat(result.outcome()).isEqualTo(AccessOutcome.GRANTED);
        assertThat(result.file().filename()).isEqualTo("rapport.pdf");
        verify(links, never()).incrementViewCountIfAllowed(any(), any());
        verifyNoInteractions(audit);
    }

    @Test
    void previewOfUnknownTokenIsLoggedAsRefusal() {
        AccessResult result = service.preview(TOKEN, IP, "agent");

        assertThat(result.outcome()).isEqualTo(AccessOutcome.NOT_FOUND);
        verify(audit).record(null, AccessOutcome.NOT_FOUND, IP, "agent");
    }
}
