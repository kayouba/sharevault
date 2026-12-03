package pro.kayouba.sharevault.web.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import pro.kayouba.sharevault.config.ClockConfig;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Document;
import pro.kayouba.sharevault.domain.Role;
import pro.kayouba.sharevault.security.JwtProperties;
import pro.kayouba.sharevault.security.JwtService;
import pro.kayouba.sharevault.security.SecurityConfig;
import pro.kayouba.sharevault.service.DocumentService;
import pro.kayouba.sharevault.service.InvalidFileException;
import pro.kayouba.sharevault.service.ResourceForbiddenException;
import pro.kayouba.sharevault.service.ResourceNotFoundException;
import pro.kayouba.sharevault.web.dto.DocumentMapperImpl;

@WebMvcTest(DocumentController.class)
@Import({SecurityConfig.class, JwtService.class, ClockConfig.class, DocumentMapperImpl.class})
@EnableConfigurationProperties(JwtProperties.class)
class DocumentControllerTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");
    private static final AppUser ALICE = new AppUser("alice@example.com", "h", "Alice", Role.USER, NOW);
    private static final Document REPORT = new Document(ALICE, "rapport.pdf", "application/pdf", 42,
            "k".repeat(43), "sha", NOW);
    private static final MockMultipartFile PDF_FILE = new MockMultipartFile("file", "rapport.pdf",
            "application/pdf", "%PDF-1.7".getBytes());

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JwtService jwtService;
    @MockitoBean
    private DocumentService documentService;

    private String bearer() {
        return "Bearer " + jwtService.issue(ALICE).token();
    }

    @Test
    void listWithoutTokenIsUnauthorized() throws Exception {
        mvc.perform(get("/api/documents")).andExpect(status().isUnauthorized());
    }

    @Test
    void uploadReturnsCreatedDocumentWithoutStorageKey() throws Exception {
        when(documentService.upload(eq(ALICE.getId()), eq("rapport.pdf"), eq("application/pdf"), any()))
                .thenReturn(REPORT);

        mvc.perform(multipart("/api/documents").file(PDF_FILE).header("Authorization", bearer()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.originalFilename").value("rapport.pdf"))
                .andExpect(jsonPath("$.storageKey").doesNotExist());
    }

    @Test
    void uploadOfDisallowedTypeIsBadRequest() throws Exception {
        when(documentService.upload(any(), any(), any(), any()))
                .thenThrow(new InvalidFileException("Type de fichier non autorisé"));

        mvc.perform(multipart("/api/documents").file(PDF_FILE).header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void uploadOverSizeLimitIsBadRequest() throws Exception {
        when(documentService.upload(any(), any(), any(), any()))
                .thenThrow(new MaxUploadSizeExceededException(10));

        mvc.perform(multipart("/api/documents").file(PDF_FILE).header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Le fichier dépasse la taille maximale autorisée"));
    }

    @Test
    void anotherUsersDocumentIsForbidden() throws Exception {
        when(documentService.get(eq(ALICE.getId()), any())).thenThrow(new ResourceForbiddenException());

        mvc.perform(get("/api/documents/{id}", UUID.randomUUID()).header("Authorization", bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingDocumentIsNotFound() throws Exception {
        when(documentService.get(eq(ALICE.getId()), any())).thenThrow(new ResourceNotFoundException());

        mvc.perform(get("/api/documents/{id}", UUID.randomUUID()).header("Authorization", bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void listIsPaginatedNewestFirst() throws Exception {
        PageRequest expected = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "createdAt"));
        when(documentService.list(ALICE.getId(), expected)).thenReturn(new PageImpl<>(List.of(REPORT), expected, 6));

        mvc.perform(get("/api/documents").param("page", "1").param("size", "5").header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].originalFilename").value("rapport.pdf"))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void pageSizeAboveLimitIsBadRequest() throws Exception {
        mvc.perform(get("/api/documents").param("size", "1000").header("Authorization", bearer()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        UUID id = UUID.randomUUID();

        mvc.perform(delete("/api/documents/{id}", id).header("Authorization", bearer()))
                .andExpect(status().isNoContent());
        verify(documentService).delete(ALICE.getId(), id);
    }
}
