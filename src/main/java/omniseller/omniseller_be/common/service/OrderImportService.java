package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.common.dto.ImportedOrder;

import java.util.List;
import java.util.UUID;

public interface OrderImportService {

    int upsertOrders(UUID shopId, List<ImportedOrder> orders);
}
