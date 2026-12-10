package omniseller.omniseller_be.product.service;

import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;

import java.util.List;
import java.util.UUID;

public interface PricingService {

    PricingResponse calculate(UUID workspaceId, PricingRequest request);

    List<PricingResponse> calculateAll(UUID workspaceId, UUID shopId, List<PricingRequest> requests);
}
