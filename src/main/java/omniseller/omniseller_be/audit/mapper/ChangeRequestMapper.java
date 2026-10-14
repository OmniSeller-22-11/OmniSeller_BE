package omniseller.omniseller_be.audit.mapper;

import omniseller.omniseller_be.audit.dto.request.ChangeRequestRequest;
import omniseller.omniseller_be.audit.dto.response.ChangeRequestResponse;
import omniseller.omniseller_be.audit.entity.ChangeRequest;
import omniseller.omniseller_be.common.mapper.MapStructConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface ChangeRequestMapper {

    @Mapping(source = "workspace.id", target = "workspaceId")
    @Mapping(source = "membership.id", target = "membershipId")
    ChangeRequestResponse toResponse(ChangeRequest entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "workspace", ignore = true)
    @Mapping(target = "membership", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "confirmedAt", ignore = true)
    ChangeRequest toEntity(ChangeRequestRequest request);
}
