package omniseller.omniseller_be.product.service;

import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;

import java.util.UUID;

public interface PricingService {

    PricingResponse calculate(UUID workspaceId, PricingRequest request);
}
