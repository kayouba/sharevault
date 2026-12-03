package pro.kayouba.sharevault.web.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pro.kayouba.sharevault.service.IntegrityReport;
import pro.kayouba.sharevault.service.ShareLinkService;
import pro.kayouba.sharevault.web.dto.AccessLogEntryResponse;
import pro.kayouba.sharevault.web.dto.CreateLinkRequest;
import pro.kayouba.sharevault.web.dto.ExtendLinkRequest;
import pro.kayouba.sharevault.web.dto.ShareLinkMapper;
import pro.kayouba.sharevault.web.dto.ShareLinkResponse;

@RestController
@RequestMapping("/api")
public class ShareLinkController {

    private final ShareLinkService shareLinkService;
    private final ShareLinkMapper mapper;

    public ShareLinkController(ShareLinkService shareLinkService, ShareLinkMapper mapper) {
        this.shareLinkService = shareLinkService;
        this.mapper = mapper;
    }

    @PostMapping("/documents/{documentId}/links")
    @ResponseStatus(HttpStatus.CREATED)
    public ShareLinkResponse create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID documentId,
                                    @Valid @RequestBody CreateLinkRequest request) {
        return mapper.toResponse(shareLinkService.create(userId(jwt), documentId, request.expiresAt(),
                request.maxViews(), request.password()));
    }

    @GetMapping("/documents/{documentId}/links")
    public List<ShareLinkResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID documentId) {
        return mapper.toLinkResponses(shareLinkService.listForDocument(userId(jwt), documentId));
    }

    @PatchMapping("/links/{linkId}/revoke")
    public ShareLinkResponse revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID linkId) {
        return mapper.toResponse(shareLinkService.revoke(userId(jwt), linkId));
    }

    @PatchMapping("/links/{linkId}/extend")
    public ShareLinkResponse extend(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID linkId,
                                    @Valid @RequestBody ExtendLinkRequest request) {
        return mapper.toResponse(shareLinkService.extend(userId(jwt), linkId, request.expiresAt(),
                request.maxViews()));
    }

    @PatchMapping("/links/{linkId}/restore")
    public ShareLinkResponse restore(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID linkId) {
        return mapper.toResponse(shareLinkService.restore(userId(jwt), linkId));
    }

    @GetMapping("/links/{linkId}/access-log")
    public List<AccessLogEntryResponse> accessLog(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID linkId) {
        return mapper.toLogResponses(shareLinkService.accessLog(userId(jwt), linkId));
    }

    @GetMapping("/links/{linkId}/audit-integrity")
    public IntegrityReport auditIntegrity(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID linkId) {
        return shareLinkService.auditIntegrity(userId(jwt), linkId);
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
