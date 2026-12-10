package omniseller.omniseller_be.product;

import omniseller.omniseller_be.ai.AiTestFixtures;
import omniseller.omniseller_be.product.config.ListingRulesConfig;
import omniseller.omniseller_be.product.dto.request.ListingDraftRequest;
import omniseller.omniseller_be.product.dto.response.ListingCheckResponse;
import omniseller.omniseller_be.product.dto.response.ListingCriterion;
import omniseller.omniseller_be.product.dto.response.ListingIssue;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.product.service.implement.ListingCheckServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ListingCheckServiceImplTest {

    private static final String DESCRIPTION = "Bình giữ nhiệt inox 304 dung tích 900ml, giữ nóng và lạnh đến 12 giờ.\n"
        + "- Lõi thép không gỉ 2 lớp, nắp vặn kín.\n- Bảo hành 12 tháng.";
    private static final List<String> NINE_IMAGES = IntStream.range(0, 9).mapToObj(index -> index + ".jpg").toList();

    private final ListingCheckServiceImpl service = new ListingCheckServiceImpl(mock(ProductService.class),
        ListingRulesConfig.load(AiTestFixtures.OBJECT_MAPPER));

    @Test
    void completeListingPassesEveryCriterion() {
        ListingCheckResponse result = service.evaluate(new ListingDraftRequest(
            "Bình giữ nhiệt inox 304 900ml giữ nóng lạnh 12 giờ", DESCRIPTION, "Nhà cửa > Bình nước",
            List.of("bình giữ nhiệt", "inox 304", "900ml"), NINE_IMAGES, "shopee"));

        assertThat(result.score()).isEqualTo(100);
        assertThat(result.criteria()).extracting(ListingCriterion::status).containsOnly("pass");
        assertThat(result.limits().titleMax()).isEqualTo(120);
    }

    @Test
    void eachCriterionReportsItsOwnIssuesAndTheChannelChangesTheLimits() {
        String longTitle = "Bình giữ nhiệt ".repeat(10).strip();
        ListingCheckResponse shopee = service.evaluate(new ListingDraftRequest(longTitle, "Ngắn", "Nhà cửa",
            List.of("quà tặng"), List.of("1.jpg"), "shopee"));
        ListingCheckResponse tiktok = service.evaluate(new ListingDraftRequest(longTitle, "Ngắn", "Nhà cửa",
            List.of("quà tặng"), List.of("1.jpg"), "tiktok_shop"));

        assertThat(issues(shopee)).contains("title.too_long", "title.repeated_word", "description.too_short",
            "keywords.too_few", "keywords.not_in_title", "category.shallow", "images.too_few");
        assertThat(issues(tiktok)).doesNotContain("title.too_long").contains("title.repeated_word");
        assertThat(shopee.criteria().getFirst().score()).isZero();
        assertThat(shopee.score()).isLessThan(tiktok.score());
    }

    @Test
    void unknownChannelFallsBackToTheDefaultRules() {
        ListingCheckResponse result = service.evaluate(new ListingDraftRequest("Bình", null, null, null, null, "lazada"));

        assertThat(result.channel()).isEqualTo("shopee");
        assertThat(issues(result)).contains("title.too_short", "description.missing", "category.missing",
            "images.too_few");
    }

    private static List<String> issues(ListingCheckResponse response) {
        return response.criteria().stream().flatMap(criterion -> criterion.issues().stream())
            .map(ListingIssue::code).toList();
    }
}
