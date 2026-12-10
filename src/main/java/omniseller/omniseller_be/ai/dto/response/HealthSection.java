package omniseller.omniseller_be.ai.dto.response;

import java.util.List;

public record HealthSection(
    String key,
    String title,
    String description,
    boolean locked,
    String requiredPlan,
    boolean failed,
    int count,
    long weeklyTotal,
    List<HealthItem> items
) {
}
