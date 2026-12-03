package pro.kayouba.sharevault.web.dto;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pro.kayouba.sharevault.domain.AccessLogEntry;
import pro.kayouba.sharevault.domain.ShareLink;

@Mapper
public interface ShareLinkMapper {

    @Mapping(target = "documentId", source = "document.id")
    ShareLinkResponse toResponse(ShareLink link);

    List<ShareLinkResponse> toLinkResponses(List<ShareLink> links);

    List<AccessLogEntryResponse> toLogResponses(List<AccessLogEntry> entries);
}
