package pro.kayouba.sharevault.web.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pro.kayouba.sharevault.config.ClockConfig;
import pro.kayouba.sharevault.domain.AccessLogEntry;
import pro.kayouba.sharevault.domain.AccessOutcome;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Document;
import pro.kayouba.sharevault.domain.Role;
import pro.kayouba.sharevault.domain.ShareLink;
import pro.kayouba.sharevault.security.JwtProperties;
import pro.kayouba.sharevault.security.JwtService;
import pro.kayouba.sharevault.security.SecurityConfig;
import pro.kayouba.sharevault.service.LinkStateConflictException;
import pro.kayouba.sharevault.service.IntegrityReport;
import pro.kayouba.sharevault.service.ResourceForbiddenException;
import pro.kayouba.sharevault.service.ShareLinkService;
import pro.kayouba.sharevault.web.dto.ShareLinkMapperImpl;

@WebMvcTest(ShareLinkController.class)
@Import({SecurityConfig.class, JwtService.class, ClockConfig.class, ShareLinkMapperImpl.class})
@EnableConfigurationProperties(JwtProperties.class)
class ShareLinkControllerTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");
    private static final AppUser ALICE = new AppUser("alice@example.com", "h", "Alice", Role.USER, NOW);
    private static final Document REPORT = new Document(ALICE, "rapport.pdf", "application/pdf", 42,
            "k".repeat(43), "sha", NOW);
    private static final ShareLink LINK = new ShareLink(REPORT, ALICE, "t".repeat(43), NOW.plusSeconds(3600), 3,
            "bcrypt-hash", NOW);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JwtService jwtService;
    @MockitoBean
    private ShareLinkService shareLinkService;

    private String bearer() {
        return "Bearer " + jwtService.issue(ALICE).token();
    }

    @Test
    void createReturnsLinkWithTokenButNeverThePasswordHash() throws Exception {
        when(shareLinkService.create(eq(ALICE.getId()), eq(REPORT.getId()), any(), eq(3), eq("link-password")))
                .thenReturn(LINK);

        mvc.perform(post("/api/documents/{id}/links", REPORT.getId()).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expiresAt": "2026-11-30T13:00:00Z", "maxViews": 3, "password": "link-password"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("t".repeat(43)))
                .andExpect(jsonPath("$.documentId").value(REPORT.getId().toString()))
                .andExpect(jsonPath("$.passwordProtected").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void createRejectsNegativeQuotaBeforeCallingTheService() throws Exception {
        mvc.perform(post("/api/documents/{id}/links", REPORT.getId()).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"maxViews\": -1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.maxViews").exists());
        verifyNoInteractions(shareLinkService);
    }

    @Test
    void createWithoutTokenIsUnauthorized() throws Exception {
        mvc.perform(post("/api/documents/{id}/links", REPORT.getId())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listReturnsLinksOfTheDocument() throws Exception {
        when(shareLinkService.listForDocument(ALICE.getId(), REPORT.getId())).thenReturn(List.of(LINK));

        mvc.perform(get("/api/documents/{id}/links", REPORT.getId()).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(LINK.getId().toString()));
    }

    @Test
    void revokeReturnsTheUpdatedLink() throws Exception {
        ShareLink revoked = new ShareLink(REPORT, ALICE, "r".repeat(43), null, null, null, NOW);
        revoked.revoke(NOW);
        when(shareLinkService.revoke(ALICE.getId(), revoked.getId())).thenReturn(revoked);

        mvc.perform(patch("/api/links/{id}/revoke", revoked.getId()).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revokedAt").value("2026-11-30T12:00:00Z"));
    }

    @Test
    void accessLogOfAnotherUsersLinkIsForbidden() throws Exception {
        when(shareLinkService.accessLog(eq(ALICE.getId()), any())).thenThrow(new ResourceForbiddenException());

        mvc.perform(get("/api/links/{id}/access-log", UUID.randomUUID()).header("Authorization", bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void accessLogExposesOutcomeAndHashedIpOnly() throws Exception {
        AccessLogEntry entry = new AccessLogEntry(LINK.getId(), NOW, AccessOutcome.BAD_PASSWORD, "a".repeat(64),
                "agent", "0".repeat(64), "b".repeat(64));
        when(shareLinkService.accessLog(ALICE.getId(), LINK.getId())).thenReturn(List.of(entry));

        mvc.perform(get("/api/links/{id}/access-log", LINK.getId()).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].outcome").value("BAD_PASSWORD"))
                .andExpect(jsonPath("$[0].ipHash").value("a".repeat(64)));
    }

    @Test
    void auditIntegrityReportsTheFirstBrokenEntry() throws Exception {
        when(shareLinkService.auditIntegrity(ALICE.getId(), LINK.getId())).thenReturn(IntegrityReport.brokenAt(1));

        mvc.perform(get("/api/links/{id}/audit-integrity", LINK.getId()).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.firstBrokenIndex").value(1));
    }

    @Test
    void extendPassesTheNewLimitsAndReturnsTheLink() throws Exception {
        ShareLink extended = new ShareLink(REPORT, ALICE, "e".repeat(43), NOW.plusSeconds(86_400), 5, null, NOW);
        when(shareLinkService.extend(ALICE.getId(), extended.getId(), NOW.plusSeconds(86_400), 5)).thenReturn(extended);

        mvc.perform(patch("/api/links/{id}/extend", extended.getId()).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expiresAt\":\"2026-12-01T12:00:00Z\",\"maxViews\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxViews").value(5));
    }

    @Test
    void extendRejectsNegativeQuotaBeforeCallingTheService() throws Exception {
        mvc.perform(patch("/api/links/{id}/extend", UUID.randomUUID()).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxViews\":-1}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(shareLinkService);
    }

    @Test
    void restoreRefusedByTheServiceIsAConflict() throws Exception {
        UUID linkId = UUID.randomUUID();
        String reason = "La révocation date de plus de 10 minutes : créez un nouveau lien";
        when(shareLinkService.restore(ALICE.getId(), linkId)).thenThrow(new LinkStateConflictException(reason));

        mvc.perform(patch("/api/links/{id}/restore", linkId).header("Authorization", bearer()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(reason));
    }
}
