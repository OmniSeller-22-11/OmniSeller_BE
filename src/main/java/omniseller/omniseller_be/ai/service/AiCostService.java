package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.cost.AiCostReport;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;

import java.util.UUID;

public interface AiCostService {

    AiCostReport report(int days);

    int checkBudget();

    void recordBackground(UUID workspaceId, String purpose, AiGatewayResult result);
}
