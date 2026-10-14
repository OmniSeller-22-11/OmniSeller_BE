package omniseller.omniseller_be.content.mapper;

import omniseller.omniseller_be.common.mapper.MapStructConfig;
import omniseller.omniseller_be.content.dto.response.ContentCheckResponse;
import omniseller.omniseller_be.content.entity.ContentCheck;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface ContentCheckMapper {

    @Mapping(source = "productListing.id", target = "productListingId")
    ContentCheckResponse toResponse(ContentCheck entity);
}
