package omniseller.omniseller_be.content.service;

import omniseller.omniseller_be.content.dto.response.ContentCheckResponse;

import java.util.List;
import java.util.UUID;

public interface ContentCheckService {

    List<ContentCheckResponse> getByWorkspace(UUID workspaceId);

    List<ContentCheckResponse> getByProductListing(UUID workspaceId, UUID productListingId);

    ContentCheckResponse triggerCheck(UUID workspaceId, UUID productListingId);
}
