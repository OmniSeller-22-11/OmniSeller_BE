package omniseller.omniseller_be.product.service;

import omniseller.omniseller_be.product.dto.request.ListingDraftRequest;
import omniseller.omniseller_be.product.dto.response.ListingCheckResponse;

import java.util.UUID;

public interface ListingCheckService {

    ListingCheckResponse evaluate(ListingDraftRequest draft);

    ListingCheckResponse check(UUID workspaceId, UUID productId, String channel);

    int titleMax(String channel);
}
