package omniseller.omniseller_be.ai.dto.cost;

import java.math.BigDecimal;
import java.util.UUID;

public record AiCostWorkspace(
    UUID workspaceId,
    String workspaceName,
    BigDecimal costUsd,
    long requests,
    long background
) {
}
