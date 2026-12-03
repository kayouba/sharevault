package pro.kayouba.sharevault.web.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pro.kayouba.sharevault.config.ClockConfig;
import pro.kayouba.sharevault.domain.AccessOutcome;
import pro.kayouba.sharevault.security.JwtProperties;
import pro.kayouba.sharevault.security.JwtService;
import pro.kayouba.sharevault.security.SecurityConfig;
import pro.kayouba.sharevault.service.AccessResult;
import pro.kayouba.sharevault.service.PublicAccessService;
import pro.kayouba.sharevault.service.SharedFile;
import pro.kayouba.sharevault.service.StorageService;

@WebMvcTest(PublicAccessController.class)
@Import({SecurityConfig.class, JwtService.class, ClockConfig.class})
@EnableConfigurationProperties(JwtProperties.class)
class PublicAccessControllerTest {

    private static final String TOKEN = "t".repeat(43);
    private static final SharedFile FILE = new SharedFile("k".repeat(43), "rapport été.pdf", "application/pdf", 8);

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PublicAccessService publicAccessService;
    @MockitoBean
    private StorageService storage;

    private MockHttpServletResponse downloadRefusedWith(AccessOutcome outcome) throws Exception {
        when(publicAccessService.download(eq(TOKEN), any(), any(), any())).thenReturn(new AccessResult(outcome, null));
        return mvc.perform(post("/api/public/{token}/download", TOKEN)).andReturn().getResponse();
    }

    @Test
    void notFoundRevokedAndExpiredGiveStrictlyIdenticalResponses() throws Exception {
        Set<String> distinctResponses = new HashSet<>();
        for (AccessOutcome outcome : EnumSet.of(AccessOutcome.NOT_FOUND, AccessOutcome.REVOKED,
                AccessOutcome.EXPIRED)) {
            MockHttpServletResponse response = downloadRefusedWith(outcome);
            assertThat(response.getStatus()).isEqualTo(404);
            distinctResponses.add(response.getStatus() + response.getContentType()
                    + response.getContentAsString(StandardCharsets.UTF_8));
        }
        assertThat(distinctResponses).hasSize(1);
    }

    @Test
    void previewOfRevokedLinkLooksExactlyLikeAnUnknownToken() throws Exception {
        when(publicAccessService.preview(eq(TOKEN), any(), any()))
                .thenReturn(new AccessResult(AccessOutcome.NOT_FOUND, null));
        String unknown = mvc.perform(get("/api/public/{token}", TOKEN)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        when(publicAccessService.preview(eq(TOKEN), any(), any()))
                .thenReturn(new AccessResult(AccessOutcome.REVOKED, null));

        mvc.perform(get("/api/public/{token}", TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(content().string(unknown));
    }

    @Test
    void exhaustedQuotaIsGone() throws Exception {
        assertThat(downloadRefusedWith(AccessOutcome.QUOTA_EXCEEDED).getStatus()).isEqualTo(410);
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        assertThat(downloadRefusedWith(AccessOutcome.BAD_PASSWORD).getStatus()).isEqualTo(401);
    }

    @Test
    void previewOfProtectedLinkRevealsOnlyThatAPasswordIsRequired() throws Exception {
        when(publicAccessService.preview(eq(TOKEN), any(), any()))
                .thenReturn(new AccessResult(AccessOutcome.BAD_PASSWORD, null));

        mvc.perform(get("/api/public/{token}", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordRequired").value(true))
                .andExpect(jsonPath("$.filename").doesNotExist());
    }

    @Test
    void grantedDownloadStreamsTheFileAsAttachmentWithoutCaching() throws Exception {
        when(publicAccessService.download(eq(TOKEN), eq("link-password"), any(), any()))
                .thenReturn(new AccessResult(AccessOutcome.GRANTED, FILE));
        when(storage.open(FILE.storageKey())).thenReturn(new ByteArrayInputStream("%PDF-1.7".getBytes()));

        mvc.perform(post("/api/public/{token}/download", TOKEN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\": \"link-password\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes("%PDF-1.7".getBytes()))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"=?UTF-8?Q?rapport_=C3=A9t=C3=A9.pdf?=\"; "
                                + "filename*=UTF-8''rapport%20%C3%A9t%C3%A9.pdf"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void downloadWithoutBodyIsAllowed() throws Exception {
        when(publicAccessService.download(eq(TOKEN), isNull(), any(), any()))
                .thenReturn(new AccessResult(AccessOutcome.GRANTED, FILE));
        when(storage.open(FILE.storageKey())).thenReturn(new ByteArrayInputStream("%PDF-1.7".getBytes()));

        mvc.perform(post("/api/public/{token}/download", TOKEN)).andExpect(status().isOk());
    }
}
