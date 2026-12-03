package pro.kayouba.sharevault.web.dto;

import org.mapstruct.Mapper;
import pro.kayouba.sharevault.domain.Document;

@Mapper
public interface DocumentMapper {

    DocumentResponse toResponse(Document document);
}
