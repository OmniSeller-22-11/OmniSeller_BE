package omniseller.omniseller_be.product.service;

import omniseller.omniseller_be.product.dto.response.ListingAuditReport;

import java.util.UUID;

public interface ListingAuditService {

    ListingAuditReport audit(UUID workspaceId);
}
