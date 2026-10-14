package omniseller.omniseller_be.ai.mapper;

import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.entity.AiInteraction;
import omniseller.omniseller_be.common.mapper.MapStructConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface AiInteractionMapper {

    @Mapping(source = "membership.id", target = "membershipId")
    @Mapping(source = "product.id", target = "productId")
    @Mapping(source = "shop.id", target = "shopId")
    AiInteractionResponse toResponse(AiInteraction entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "membership", ignore = true)
    @Mapping(target = "product", ignore = true)
    @Mapping(target = "shop", ignore = true)
    @Mapping(target = "verdict", ignore = true)
    @Mapping(target = "riskLevel", ignore = true)
    @Mapping(target = "aiReason", ignore = true)
    @Mapping(target = "aiSuggestion", ignore = true)
    @Mapping(target = "userAction", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    AiInteraction toEntity(AiInteractionRequest request);
}
