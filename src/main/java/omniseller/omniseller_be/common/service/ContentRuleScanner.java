package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.common.dto.ContentRuleHit;
import omniseller.omniseller_be.common.dto.ContentRulePackInfo;

import java.util.List;

public interface ContentRuleScanner {

    List<ContentRuleHit> scan(String text, String channel);

    String rewrite(String text, List<ContentRuleHit> hits);

    ContentRulePackInfo info();

    List<ContentRulePackInfo.Rule> catalog(String channel);
}
