package omniseller.omniseller_be.site.dto.response;

import java.util.UUID;

public record SiteAssetResponse(UUID id, String url, String contentType, int sizeBytes) {}
