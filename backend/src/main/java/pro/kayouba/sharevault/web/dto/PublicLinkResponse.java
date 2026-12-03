package pro.kayouba.sharevault.web.dto;

import pro.kayouba.sharevault.service.SharedFile;

/**
 * Métadonnées publiques d'un lien. Pour un lien protégé, seul {@code passwordRequired} est renseigné.
 */
public record PublicLinkResponse(boolean passwordRequired, String filename, String contentType, Long sizeBytes) {

    public static PublicLinkResponse protectedLink() {
        return new PublicLinkResponse(true, null, null, null);
    }

    public static PublicLinkResponse of(SharedFile file) {
        return new PublicLinkResponse(false, file.filename(), file.contentType(), file.sizeBytes());
    }
}
