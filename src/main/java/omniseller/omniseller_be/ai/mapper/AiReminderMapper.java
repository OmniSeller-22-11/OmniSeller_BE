package omniseller.omniseller_be.ai.mapper;

import omniseller.omniseller_be.ai.dto.response.AiReminderResponse;
import omniseller.omniseller_be.ai.entity.AiReminder;
import omniseller.omniseller_be.common.mapper.MapStructConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface AiReminderMapper {

    @Mapping(source = "targetProduct.id", target = "targetProductId")
    @Mapping(target = "prepared", ignore = true)
    AiReminderResponse toResponse(AiReminder entity);
}
