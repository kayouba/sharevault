package pro.kayouba.sharevault.web.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pro.kayouba.sharevault.domain.AccessOutcome;
import pro.kayouba.sharevault.service.AccessResult;
import pro.kayouba.sharevault.service.PublicAccessService;
import pro.kayouba.sharevault.service.SharedFile;
import pro.kayouba.sharevault.service.StorageService;
import pro.kayouba.sharevault.web.dto.DownloadRequest;
import pro.kayouba.sharevault.web.dto.PublicLinkResponse;
import pro.kayouba.sharevault.web.exception.PublicAccessDeniedException;

@RestController
@RequestMapping("/api/public/{token}")
public class PublicAccessController {

    private final PublicAccessService publicAccessService;
    private final StorageService storage;

    public PublicAccessController(PublicAccessService publicAccessService, StorageService storage) {
        this.publicAccessService = publicAccessService;
        this.storage = storage;
    }

    @GetMapping
    public PublicLinkResponse preview(@PathVariable String token, HttpServletRequest request) {
        AccessResult result = publicAccessService.preview(token, request.getRemoteAddr(),
                request.getHeader(HttpHeaders.USER_AGENT));
        if (result.passwordRequired()) {
            return PublicLinkResponse.protectedLink();
        }
        return PublicLinkResponse.of(grantedFile(result));
    }

    @PostMapping("/download")
    public ResponseEntity<Resource> download(@PathVariable String token,
                                             @Valid @RequestBody(required = false) DownloadRequest body,
                                             HttpServletRequest request) {
        AccessResult result = publicAccessService.download(token, body == null ? null : body.password(),
                request.getRemoteAddr(), request.getHeader(HttpHeaders.USER_AGENT));
        SharedFile file = grantedFile(result);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.sizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .cacheControl(CacheControl.noStore())
                .body(new InputStreamResource(storage.open(file.storageKey())));
    }

    private static SharedFile grantedFile(AccessResult result) {
        if (result.outcome() != AccessOutcome.GRANTED) {
            throw new PublicAccessDeniedException(result.outcome());
        }
        return result.file();
    }
}
