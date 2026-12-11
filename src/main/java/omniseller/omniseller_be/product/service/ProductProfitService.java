package omniseller.omniseller_be.product.service;

import omniseller.omniseller_be.product.dto.response.ProductProfitReport;

import java.util.UUID;

public interface ProductProfitService {

    ProductProfitReport report(UUID workspaceId);
}
