package omniseller.omniseller_be.content.service.implement;

import omniseller.omniseller_be.common.dto.ContentRuleHit;
import omniseller.omniseller_be.common.service.ContentRuleScanner;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.content.dto.request.ContentScanRequest;
import omniseller.omniseller_be.content.dto.response.ContentScanResponse;
import omniseller.omniseller_be.content.service.ContentScanService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class ContentScanServiceImpl implements ContentScanService {

    private static final String FEATURE = "content_check";
    private static final String CRITICAL = "critical";
    private static final String WARNING = "warning";

    private final ContentRuleScanner scanner;
    private final FeatureGateService featureGateService;

    public ContentScanServiceImpl(ContentRuleScanner scanner, FeatureGateService featureGateService) {
        this.scanner = scanner;
        this.featureGateService = featureGateService;
    }

    @Override
    public ContentScanResponse scan(UUID workspaceId, ContentScanRequest request) {
        featureGateService.requireFeature(workspaceId, FEATURE);
        List<ContentRuleHit> hits = scanner.scan(request.text(), request.channel());
        String rewritten = scanner.rewrite(request.text(), hits);
        boolean clean = scanner.scan(rewritten, request.channel()).stream()
            .noneMatch(hit -> CRITICAL.equals(hit.severity()) || WARNING.equals(hit.severity()));
        return new ContentScanResponse(scanner.info(), request.channel(), hits,
            (int) hits.stream().filter(hit -> CRITICAL.equals(hit.severity())).count(),
            (int) hits.stream().filter(hit -> WARNING.equals(hit.severity())).count(), rewritten, clean);
    }
}
