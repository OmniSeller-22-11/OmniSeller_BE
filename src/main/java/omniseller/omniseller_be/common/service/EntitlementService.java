package omniseller.omniseller_be.common.service;

import java.util.Optional;
import java.util.UUID;

public interface EntitlementService {

    void requireFeature(UUID workspaceId, String featureCode);

    Optional<String> minimumPlanFor(String featureCode);

    void requireShopCapacity(UUID workspaceId, long currentShops);

    void requireStaffCapacity(UUID workspaceId, long currentStaff);
}
