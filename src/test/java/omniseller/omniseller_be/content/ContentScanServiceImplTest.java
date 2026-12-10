package omniseller.omniseller_be.content;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.content.config.ContentRuleConfig;
import omniseller.omniseller_be.content.dto.request.ContentScanRequest;
import omniseller.omniseller_be.content.dto.response.ContentScanResponse;
import omniseller.omniseller_be.content.service.implement.ContentRuleScannerImpl;
import omniseller.omniseller_be.content.service.implement.ContentScanServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ContentScanServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();

    private final FeatureGateService featureGateService = mock(FeatureGateService.class);
    private final ContentScanServiceImpl service = new ContentScanServiceImpl(
        new ContentRuleScannerImpl(ContentRuleConfig.load(new ObjectMapper())), featureGateService);

    @Test
    void countsBySeverityAndReturnsACleanRewriteWhenEveryHitHasAReplacement() {
        ContentScanResponse response = service.scan(WORKSPACE_ID,
            new ContentScanRequest("Mẫu áo bán chạy nhất, chính hãng 100%", "shopee"));

        verify(featureGateService).requireFeature(WORKSPACE_ID, "content_check");
        assertThat(response.rulePack().version()).isEqualTo("v1");
        assertThat(response.criticalCount()).isEqualTo(1);
        assertThat(response.warningCount()).isEqualTo(1);
        assertThat(response.rewritten()).isEqualTo("Mẫu áo bán chạy, chính hãng");
        assertThat(response.rewriteClean()).isTrue();
    }

    @Test
    void flagsTheRewriteAsNotCleanWhenAPhraseNeedsManualEditing() {
        ContentScanResponse response = service.scan(WORKSPACE_ID,
            new ContentScanRequest("Kem bôi đặc trị nấm da, gọi 0912-345-678", "shopee"));

        assertThat(response.criticalCount()).isEqualTo(2);
        assertThat(response.rewriteClean()).isFalse();
    }
}
