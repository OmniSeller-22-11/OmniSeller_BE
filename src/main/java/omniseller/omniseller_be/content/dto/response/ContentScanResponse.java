package omniseller.omniseller_be.content.dto.response;

import omniseller.omniseller_be.common.dto.ContentRuleHit;
import omniseller.omniseller_be.common.dto.ContentRulePackInfo;

import java.util.List;

public record ContentScanResponse(
    ContentRulePackInfo rulePack,
    String channel,
    List<ContentRuleHit> hits,
    int criticalCount,
    int warningCount,
    String rewritten,
    boolean rewriteClean
) {
}
