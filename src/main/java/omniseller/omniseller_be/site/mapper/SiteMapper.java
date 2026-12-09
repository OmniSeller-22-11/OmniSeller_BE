package omniseller.omniseller_be.site.mapper;

import omniseller.omniseller_be.common.mapper.MapStructConfig;
import omniseller.omniseller_be.site.dto.response.SiteContentResponse;
import omniseller.omniseller_be.site.dto.response.SiteRevisionResponse;
import omniseller.omniseller_be.site.entity.SiteRevision;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface SiteMapper {

    @Mapping(source = "id", target = "revisionId")
    SiteContentResponse toContentResponse(SiteRevision revision);

    @Mapping(source = "createdBy.name", target = "publishedByName")
    SiteRevisionResponse toRevisionResponse(SiteRevision revision);
}
