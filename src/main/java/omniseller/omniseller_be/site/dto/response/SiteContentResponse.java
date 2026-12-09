package omniseller.omniseller_be.site.dto.response;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record SiteContentResponse(UUID revisionId, Map<String, Object> content, Instant updatedAt, Instant publishedAt) {

    public static SiteContentResponse empty() {
        return new SiteContentResponse(null, null, null, null);
    }
}
