package omniseller.omniseller_be.ai.mapper;

import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.entity.AiInteraction;
import omniseller.omniseller_be.common.mapper.MapStructConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class, uses = AiAnswerConverter.class)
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
    @Mapping(target = "template", ignore = true)
    @Mapping(target = "headline", ignore = true)
    @Mapping(target = "answer", ignore = true)
    @Mapping(target = "contextSnapshot", ignore = true)
    @Mapping(target = "confidence", ignore = true)
    @Mapping(target = "promptVersion", ignore = true)
    @Mapping(target = "provider", ignore = true)
    @Mapping(target = "model", ignore = true)
    @Mapping(target = "promptTokens", ignore = true)
    @Mapping(target = "completionTokens", ignore = true)
    @Mapping(target = "reasoningTokens", ignore = true)
    @Mapping(target = "latencyMs", ignore = true)
    @Mapping(target = "costUsd", ignore = true)
    @Mapping(target = "attempts", ignore = true)
    @Mapping(target = "cached", ignore = true)
    @Mapping(target = "fallback", ignore = true)
    @Mapping(target = "validationFlags", ignore = true)
    @Mapping(target = "dismissReason", ignore = true)
    @Mapping(target = "actionAt", ignore = true)
    AiInteraction toEntity(AiInteractionRequest request);
}
