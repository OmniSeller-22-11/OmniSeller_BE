package omniseller.omniseller_be.ads.mapper;

import omniseller.omniseller_be.ads.dto.request.AdCampaignRequest;
import omniseller.omniseller_be.ads.dto.response.AdCampaignResponse;
import omniseller.omniseller_be.ads.entity.AdCampaign;
import omniseller.omniseller_be.common.mapper.MapStructConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = MapStructConfig.class)
public interface AdCampaignMapper {

    @Mapping(source = "product.id", target = "productId")
    @Mapping(source = "product.name", target = "productName")
    @Mapping(source = "shop.id", target = "shopId")
    @Mapping(source = "shop.shopName", target = "shopName")
    AdCampaignResponse toResponse(AdCampaign entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "workspace", ignore = true)
    @Mapping(target = "product", ignore = true)
    @Mapping(target = "shop", ignore = true)
    @Mapping(target = "totalRevenue", ignore = true)
    @Mapping(target = "roasActual", ignore = true)
    @Mapping(target = "roasBreakeven", ignore = true)
    @Mapping(target = "healthStatus", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    AdCampaign toEntity(AdCampaignRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "workspace", ignore = true)
    @Mapping(target = "product", ignore = true)
    @Mapping(target = "shop", ignore = true)
    @Mapping(target = "totalRevenue", ignore = true)
    @Mapping(target = "roasActual", ignore = true)
    @Mapping(target = "roasBreakeven", ignore = true)
    @Mapping(target = "healthStatus", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    void updateEntity(AdCampaignRequest request, @MappingTarget AdCampaign entity);
}
