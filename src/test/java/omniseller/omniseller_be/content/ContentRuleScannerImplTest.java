package omniseller.omniseller_be.content;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.common.dto.ContentRuleHit;
import omniseller.omniseller_be.common.dto.ContentRulePackInfo;
import omniseller.omniseller_be.content.config.ContentRuleConfig;
import omniseller.omniseller_be.content.service.implement.ContentRuleScannerImpl;
import org.junit.jupiter.api.Test;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ContentRuleScannerImplTest {

    private final ContentRuleScannerImpl scanner = new ContentRuleScannerImpl(ContentRuleConfig.load(new ObjectMapper()));

    @Test
    void rulePackIsVersionedWithAnEffectiveDateAndSources() {
        ContentRulePackInfo info = scanner.info();

        assertThat(info.version()).isEqualTo("v1");
        assertThat(info.effectiveFrom()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(info.reviewNote()).isNotBlank();
        assertThat(info.rules()).allSatisfy(rule -> {
            assertThat(rule.source()).isNotBlank();
            assertThat(rule.scope()).isIn("law_vn", "shopee", "tiktok_shop");
            assertThat(rule.severity()).isIn("critical", "warning");
        });
    }

    @Test
    void scansLawAndShopeeRulesByDefaultWithScopeAndPosition() {
        String text = "Serum số 1 Hàn Quốc, cam kết trắng da, nhắn zalo 0987654321";

        List<ContentRuleHit> hits = scanner.scan(text, null);

        assertThat(hits).extracting(ContentRuleHit::code)
            .containsExactly("law.superlative", "law.guarantee", "shopee.off_platform", "shopee.off_platform");
        assertThat(hits).extracting(ContentRuleHit::scope).containsExactly("law_vn", "law_vn", "shopee", "shopee");
        assertThat(hits).allSatisfy(hit -> assertThat(text.substring(hit.start(), hit.end())).isEqualTo(hit.matched()));
    }

    @Test
    void usesTheChannelScopeInsteadOfAnotherPlatform() {
        List<ContentRuleHit> hits = scanner.scan("Kết bạn Zalo 0938 123 456 để nhận mã", "tiktok_shop");

        assertThat(hits).extracting(ContentRuleHit::code).containsOnly("tiktok.off_platform");
        assertThat(scanner.catalog("tiktok_shop")).extracting(ContentRulePackInfo.Rule::scope)
            .containsOnly("law_vn", "tiktok_shop");
    }

    @Test
    void reportsOneHitForOverlappingPhrasesAndRewritesWithTheReplacement() {
        String text = "Bình giữ nhiệt giá rẻ nhất thị trường, chính hãng 100%";

        List<ContentRuleHit> hits = scanner.scan(text, "shopee");

        assertThat(hits).extracting(ContentRuleHit::matched).containsExactly("rẻ nhất thị trường", "chính hãng 100%");
        assertThat(scanner.rewrite(text, hits)).isEqualTo("Bình giữ nhiệt giá rẻ, chính hãng");
    }

    @Test
    void keepsPhrasesWithoutAReplacementForTheSellerToRewrite() {
        String text = "Trà thảo mộc hỗ trợ chữa bệnh tiểu đường";

        List<ContentRuleHit> hits = scanner.scan(text, "shopee");

        assertThat(hits).singleElement().satisfies(hit -> {
            assertThat(hit.code()).isEqualTo("law.medical_claim");
            assertThat(hit.replacement()).isNull();
        });
        assertThat(scanner.rewrite(text, hits)).isEqualTo(text);
    }

    @Test
    void matchesDecomposedUnicodeAndIgnoresCase() {
        String decomposed = Normalizer.normalize("BÁN CHẠY NHẤT tháng này", Normalizer.Form.NFD);

        assertThat(scanner.scan(decomposed, "shopee")).extracting(ContentRuleHit::code)
            .containsExactly("law.superlative");
    }

    @Test
    void leavesOrdinarySellerWordingAlone() {
        assertThat(scanner.scan("Nên thoa kem ít nhất 2 lần mỗi ngày", "shopee")).isEmpty();
        assertThat(scanner.scan("Món đồ nhất định phải có, phối đồ thống nhất tông màu", "shopee")).isEmpty();
        assertThat(scanner.scan("Cam kết hoàn tiền nếu sản phẩm lỗi do nhà sản xuất", "shopee")).isEmpty();
        assertThat(scanner.scan("Núm ti silicon size số 1 cho bé", "shopee")).isEmpty();
        assertThat(scanner.scan("Hàng chính hãng, có hoá đơn VAT", "shopee")).isEmpty();
        assertThat(scanner.scan(" ", "shopee")).isEmpty();
    }
}
