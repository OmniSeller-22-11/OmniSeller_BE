package omniseller.omniseller_be.product;

import omniseller.omniseller_be.ai.AiTestFixtures;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.product.config.ListingRulesConfig;
import omniseller.omniseller_be.product.config.ProductProperties;
import omniseller.omniseller_be.product.dto.response.ListingAuditReport;
import omniseller.omniseller_be.product.dto.response.ListingAuditRow;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.entity.ProductListing;
import omniseller.omniseller_be.product.repository.ProductListingRepository;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.product.service.implement.ListingAuditServiceImpl;
import omniseller.omniseller_be.product.service.implement.ListingCheckServiceImpl;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.enums.Channel;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ListingAuditServiceTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();

    private final ProductListingRepository listings = mock(ProductListingRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final ListingAuditServiceImpl service = new ListingAuditServiceImpl(listings, products,
        new ListingCheckServiceImpl(mock(ProductService.class), ListingRulesConfig.load(AiTestFixtures.OBJECT_MAPPER)),
        AiTestFixtures.SCANNER, new PermissionEvaluatorImpl(), new ProductProperties(500, BigDecimal.TEN, 300, 80));

    @Test
    void scoresEachProductPerChannelWithRealRulesAndFlagsBannedClaims() {
        Shop shopeeA = shop(Channel.SHOPEE, "Shopee Chính");
        Shop shopeeB = shop(Channel.SHOPEE, "Shopee Phụ");
        Shop tiktok = shop(Channel.TIKTOK_SHOP, "TikTok");
        Product risky = product("Bình giữ nhiệt chính hãng 100% giá rẻ nhất", "Bình inox 900ml.");
        Product tidy = product("Bình giữ nhiệt inox 304 dung tích 900ml giữ nóng 12 giờ",
            "Bình giữ nhiệt inox 304 hai lớp, dung tích 900ml, giữ nóng 12 giờ và giữ lạnh 24 giờ. "
                + "Nắp chống tràn, dễ vệ sinh, phù hợp đi làm và đi học.");
        tidy.setCategoryPath("Nhà cửa > Bình nước");
        tidy.setTags(List.of("bình giữ nhiệt", "inox 304", "900ml"));
        tidy.setImages(List.of("a.jpg", "b.jpg", "c.jpg", "d.jpg", "e.jpg"));
        when(listings.findWithProductAndShop(eq(WORKSPACE_ID), eq(false), any(), any())).thenReturn(List.of(
            listing(tidy, tiktok), listing(risky, shopeeA), listing(risky, shopeeB)));
        when(products.countUnlisted(WORKSPACE_ID)).thenReturn(3L);

        ListingAuditReport report = service.audit(WORKSPACE_ID);

        assertEquals(2, report.rows().size());
        ListingAuditRow first = report.rows().get(0);
        assertEquals(risky.getId(), first.productId());
        assertEquals("shopee", first.channel());
        assertEquals(List.of("Shopee Chính", "Shopee Phụ"), first.shopNames());
        assertTrue(first.criticalRuleCount() > 0);
        assertTrue(first.needsFix());
        assertEquals(5, first.criteria().size());
        ListingAuditRow second = report.rows().get(1);
        assertEquals("tiktok_shop", second.channel());
        assertEquals(0, second.criticalRuleCount());
        assertEquals(1, report.bannedCount());
        assertEquals(3L, report.unlistedCount());
        assertEquals(80, report.passScore());
        assertFalse(report.truncated());
        assertEquals("2026-12-10", report.rulesVersion());
    }

    private static Shop shop(Channel channel, String name) {
        Shop shop = new Shop();
        shop.setId(UUID.randomUUID());
        shop.setChannel(channel);
        shop.setShopName(name);
        return shop;
    }

    private static Product product(String name, String description) {
        Product product = new Product();
        product.setId(UUID.randomUUID());
        product.setName(name);
        product.setDescription(description);
        return product;
    }

    private static ProductListing listing(Product product, Shop shop) {
        ProductListing listing = new ProductListing();
        listing.setId(UUID.randomUUID());
        listing.setProduct(product);
        listing.setShop(shop);
        return listing;
    }
}
