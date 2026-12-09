package omniseller.omniseller_be.site.service;

import omniseller.omniseller_be.site.dto.response.SiteContentResponse;
import omniseller.omniseller_be.site.dto.response.SiteRevisionResponse;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface SiteContentService {

    SiteContentResponse getPublished();

    SiteContentResponse getDraft(UUID userId);

    SiteContentResponse saveDraft(UUID userId, Map<String, Object> content);

    SiteContentResponse publish(UUID userId, String note);

    List<SiteRevisionResponse> listRevisions(UUID userId);

    SiteContentResponse restoreRevision(UUID userId, UUID revisionId);
}
