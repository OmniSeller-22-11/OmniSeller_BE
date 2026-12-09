package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.common.dto.ImportedProduct;

import java.util.List;
import java.util.UUID;

public interface ProductImportService {

    int upsertProducts(UUID workspaceId, UUID shopId, List<ImportedProduct> products);

    int countListings(UUID shopId);
}
