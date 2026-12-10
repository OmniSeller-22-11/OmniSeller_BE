package omniseller.omniseller_be.product.dto.response;

import omniseller.omniseller_be.common.dto.ContentRuleHit;

import java.util.List;
import java.util.UUID;

public record ListingAuditRow(
    UUID productId,
    String productName,
    String productSku,
    String channel,
    List<String> shopNames,
    int score,
    List<ListingCriterion> criteria,
    int criticalRuleCount,
    int warningRuleCount,
    List<ContentRuleHit> ruleHits,
    boolean needsFix
) {
}
