package omniseller.omniseller_be.promotion.mapper;

import omniseller.omniseller_be.common.mapper.MapStructConfig;
import omniseller.omniseller_be.promotion.dto.request.PromotionRequest;
import omniseller.omniseller_be.promotion.dto.response.PromotionResponse;
import omniseller.omniseller_be.promotion.entity.Promotion;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(config = MapStructConfig.class)
public interface PromotionMapper {

    PromotionResponse toResponse(Promotion entity);

    Promotion toEntity(PromotionRequest request);

    void updateEntity(PromotionRequest request, @MappingTarget Promotion entity);
}
