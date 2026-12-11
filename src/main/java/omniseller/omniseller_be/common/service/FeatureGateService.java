package omniseller.omniseller_be.common.service;

import java.util.UUID;

public interface FeatureGateService {

    void requireFeature(UUID workspaceId, String featureCode);

    boolean hasFeature(UUID workspaceId, String featureCode);

    int getRemainingAiQuota(UUID workspaceId);

    void consumeAiQuota(UUID workspaceId);

    void refundAiQuota(UUID workspaceId);
}
