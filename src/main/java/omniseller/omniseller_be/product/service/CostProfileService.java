package omniseller.omniseller_be.product.service;

import omniseller.omniseller_be.product.dto.request.CostProfileRequest;
import omniseller.omniseller_be.product.dto.response.CostProfileResponse;

import java.util.List;
import java.util.UUID;

public interface CostProfileService {

    List<CostProfileResponse> getByWorkspace(UUID workspaceId);

    List<CostProfileResponse> getByProduct(UUID workspaceId, UUID productId);

    CostProfileResponse upsert(UUID workspaceId, CostProfileRequest request);
}
