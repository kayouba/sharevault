package pro.kayouba.sharevault.web.dto;

import org.mapstruct.Mapper;
import pro.kayouba.sharevault.domain.AppUser;

@Mapper
public interface UserMapper {

    UserResponse toResponse(AppUser user);
}
