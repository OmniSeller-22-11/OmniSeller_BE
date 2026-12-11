package omniseller.omniseller_be.product;

import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.product.config.ProductProperties;
import omniseller.omniseller_be.product.dto.ProfitBreakdown;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.dto.response.ProductProfitReport;
import omniseller.omniseller_be.product.dto.response.ProductProfitRow;
import omniseller.omniseller_be.product.entity.CostProfile;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.entity.ProductListing;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.repository.CostProfileRepository;
import omniseller.omniseller_be.product.repository.ProductListingRepository;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.PricingService;
import omniseller.omniseller_be.product.service.implement.ProductProfitServiceImpl;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.workspace.AccessFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductProfitServiceTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final BigDecimal TARGET = BigDecimal.TEN;

    private final ProductListingRepository listings = mock(ProductListingRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final CostProfileRepository costProfiles = mock(CostProfileRepository.class);
    private final PricingService pricing = mock(PricingService.class);
    private final ProductProfitServiceImpl service = new ProductProfitServiceImpl(listings, products, costProfiles,
        pricing, new PermissionEvaluatorImpl(), new ProductProperties(2, TARGET, 300, 80));

    @AfterEach
    void clear() {
        WorkspaceAccessHolder.clear();
    }

    @Test
    void rowsComeFromTheFeeCalculatorWithChannelPriceAndSavedShippingAndAds() {
        Shop shopee = shop(Channel.SHOPEE, "Shopee Chính");
        ProductListing tee = listing(product("Áo thun", 199_000L, 90_000L), shopee, 189_000L);
        ProductListing cup = listing(product("Cốc sứ", 50_000L, null), shopee, null);
        CostProfile saved = new CostProfile();
        saved.setProduct(tee.getProduct());
        saved.setShop(shopee);
        saved.setShippingCost(15_000L);
        saved.setAdCostPerOrder(20_000L);
        when(listings.findWithProductAndShop(eq(WORKSPACE_ID), eq(false), any(), any())).thenReturn(List.of(tee, cup));
        when(costProfiles.findByProductWorkspaceId(WORKSPACE_ID)).thenReturn(List.of(saved));
        when(products.countUnlisted(WORKSPACE_ID)).thenReturn(4L);
        when(pricing.calculateAll(eq(WORKSPACE_ID), eq(shopee.getId()), anyList()))
            .thenReturn(List.of(priced(-8_000, "-4.2", 205_000L)));

        ProductProfitReport report = service.report(WORKSPACE_ID);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PricingRequest>> sent = ArgumentCaptor.forClass(List.class);
        verify(pricing).calculateAll(eq(WORKSPACE_ID), eq(shopee.getId()), sent.capture());
        PricingRequest request = sent.getValue().get(0);
        assertEquals(1, sent.getValue().size());
        assertEquals(189_000L, request.price());
        assertEquals(90_000L, request.costOfGoods());
        assertEquals(15_000L, request.shippingCost());
        assertEquals(20_000L, request.adCostPerOrder());
        assertEquals(TARGET, request.targetMarginPct());

        ProductProfitRow first = report.rows().get(0);
        assertEquals("Áo thun", first.productName());
        assertEquals("shopee", first.channel());
        assertEquals(-8_000L, first.profitPerOrder());
        assertEquals(205_000L, first.breakevenPrice());
        assertEquals(List.of(FeeType.SERVICE), first.missingFeeTypes());
        ProductProfitRow second = report.rows().get(1);
        assertNull(second.profitPerOrder());
        assertEquals(50_000L, second.price());
        assertEquals(1, report.pricedCount());
        assertEquals(1, report.losingCount());
        assertEquals(1, report.missingCostCount());
        assertEquals(new BigDecimal("-4.2"), report.averageMarginPct());
        assertEquals(-8_000L, report.averageProfitPerOrder());
        assertEquals(4L, report.unlistedCount());
        assertFalse(report.truncated());
    }

    @Test
    void listIsCappedAndScopedStaffAskOnlyForTheirShops() {
        Shop shop = shop(Channel.TIKTOK_SHOP, "TikTok");
        List<ProductListing> three = List.of(listing(product("A", 10_000L, null), shop, null),
            listing(product("B", 10_000L, null), shop, null), listing(product("C", 10_000L, null), shop, null));
        when(listings.findWithProductAndShop(eq(WORKSPACE_ID), anyBoolean(), any(), any())).thenReturn(three);
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(shop.getId()), Map.of());

        ProductProfitReport report = service.report(WORKSPACE_ID);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<UUID>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(listings).findWithProductAndShop(eq(WORKSPACE_ID), eq(true), ids.capture(), any());
        assertEquals(Set.of(shop.getId()), Set.copyOf(ids.getValue()));
        assertEquals(2, report.rows().size());
        assertTrue(report.truncated());
        assertNull(report.averageMarginPct());
    }

    private static PricingResponse priced(long profit, String marginPct, Long breakeven) {
        ProfitBreakdown breakdown = new ProfitBreakdown(189_000, 90_000, List.of(), 40_000, 15_000, 0, 0, 12_000,
            new BigDecimal("6.3"), 20_000, profit, new BigDecimal(marginPct), BigDecimal.ONE, null, null);
        return new PricingResponse(breakdown, List.of(FeeType.SERVICE), breakeven, TARGET, null, null, null);
    }

    private static Shop shop(Channel channel, String name) {
        Shop shop = new Shop();
        shop.setId(UUID.randomUUID());
        shop.setChannel(channel);
        shop.setShopName(name);
        return shop;
    }

    private static Product product(String name, Long price, Long cost) {
        Product product = new Product();
        product.setId(UUID.randomUUID());
        product.setName(name);
        product.setSku(name.toUpperCase());
        product.setPrice(price);
        product.setCostOfGoods(cost);
        return product;
    }

    private static ProductListing listing(Product product, Shop shop, Long channelPrice) {
        ProductListing listing = new ProductListing();
        listing.setId(UUID.randomUUID());
        listing.setProduct(product);
        listing.setShop(shop);
        listing.setChannelPrice(channelPrice);
        return listing;
    }
}
