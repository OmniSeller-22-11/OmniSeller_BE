package omniseller.omniseller_be.promotion.service;

import omniseller.omniseller_be.promotion.dto.request.PromotionRequest;
import omniseller.omniseller_be.promotion.dto.request.PromotionSimulationRequest;
import omniseller.omniseller_be.promotion.dto.response.PromotionResponse;
import omniseller.omniseller_be.promotion.dto.response.PromotionSimulationResponse;

import java.util.List;
import java.util.UUID;

public interface PromotionService {

    List<PromotionResponse> getByWorkspace(UUID workspaceId);

    PromotionResponse create(UUID workspaceId, PromotionRequest request);

    PromotionResponse getById(UUID workspaceId, UUID promotionId);

    PromotionSimulationResponse simulate(UUID workspaceId, PromotionSimulationRequest request);

    PromotionSimulationResponse simulateSaved(UUID workspaceId, UUID promotionId, UUID shopId);
}
