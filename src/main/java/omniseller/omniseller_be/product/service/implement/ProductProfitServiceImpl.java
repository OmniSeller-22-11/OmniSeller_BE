package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.product.config.ProductProperties;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.dto.response.ProductProfitReport;
import omniseller.omniseller_be.product.dto.response.ProductProfitRow;
import omniseller.omniseller_be.product.entity.CostProfile;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.entity.ProductListing;
import omniseller.omniseller_be.product.repository.CostProfileRepository;
import omniseller.omniseller_be.product.repository.ProductListingRepository;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.PricingService;
import omniseller.omniseller_be.product.service.ProductProfitService;
import omniseller.omniseller_be.shop.entity.Shop;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ProductProfitServiceImpl implements ProductProfitService {

    private static final UUID NO_SHOP = new UUID(0L, 0L);

    private final ProductListingRepository listingRepository;
    private final ProductRepository productRepository;
    private final CostProfileRepository costProfileRepository;
    private final PricingService pricingService;
    private final PermissionEvaluator permissionEvaluator;
    private final ProductProperties properties;

    public ProductProfitServiceImpl(ProductListingRepository listingRepository,
                                    ProductRepository productRepository,
                                    CostProfileRepository costProfileRepository,
                                    PricingService pricingService,
                                    PermissionEvaluator permissionEvaluator,
                                    ProductProperties properties) {
        this.listingRepository = listingRepository;
        this.productRepository = productRepository;
        this.costProfileRepository = costProfileRepository;
        this.pricingService = pricingService;
        this.permissionEvaluator = permissionEvaluator;
        this.properties = properties;
    }

    @Override
    public ProductProfitReport report(UUID workspaceId) {
        Optional<Set<UUID>> scope = permissionEvaluator.shopScope();
        Collection<UUID> shopIds = scope.isEmpty() || scope.get().isEmpty() ? List.of(NO_SHOP) : scope.get();
        List<ProductListing> listings = listingRepository.findWithProductAndShop(workspaceId, scope.isPresent(),
            shopIds, PageRequest.of(0, properties.profitListMax() + 1));
        boolean truncated = listings.size() > properties.profitListMax();
        if (truncated) {
            listings = listings.subList(0, properties.profitListMax());
        }
        Map<String, CostProfile> overrides = new HashMap<>();
        for (CostProfile profile : costProfileRepository.findByProductWorkspaceId(workspaceId)) {
            overrides.put(key(profile.getProduct().getId(), profile.getShop().getId()), profile);
        }

        Map<UUID, List<ProductListing>> pricedByShop = new LinkedHashMap<>();
        int missingCost = 0;
        for (ProductListing listing : listings) {
            if (priceOf(listing) == null || listing.getProduct().getCostOfGoods() == null) {
                missingCost++;
                continue;
            }
            pricedByShop.computeIfAbsent(listing.getShop().getId(), id -> new ArrayList<>()).add(listing);
        }
        Map<UUID, PricingResponse> results = new HashMap<>();
        for (Map.Entry<UUID, List<ProductListing>> entry : pricedByShop.entrySet()) {
            List<PricingRequest> requests = entry.getValue().stream()
                .map(listing -> request(listing, overrides.get(key(listing))))
                .toList();
            List<PricingResponse> priced = pricingService.calculateAll(workspaceId, entry.getKey(), requests);
            for (int i = 0; i < priced.size(); i++) {
                results.put(entry.getValue().get(i).getId(), priced.get(i));
            }
        }

        List<ProductProfitRow> rows = new ArrayList<>();
        for (ProductListing listing : listings) {
            rows.add(row(listing, overrides.get(key(listing)), results.get(listing.getId())));
        }
        List<ProductProfitRow> priced = rows.stream().filter(row -> row.profitPerOrder() != null).toList();
        int losing = (int) priced.stream().filter(row -> row.profitPerOrder() < 0).count();
        BigDecimal averageMargin = priced.isEmpty() ? null : priced.stream()
            .map(ProductProfitRow::marginPct)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .divide(BigDecimal.valueOf(priced.size()), 1, RoundingMode.HALF_UP);
        Long averageProfit = priced.isEmpty() ? null : Math.round(priced.stream()
            .mapToLong(ProductProfitRow::profitPerOrder).average().orElse(0));
        return new ProductProfitReport(rows, priced.size(), losing, averageMargin, averageProfit, missingCost,
            productRepository.countUnlisted(workspaceId), truncated, properties.targetMarginPct());
    }

    private PricingRequest request(ProductListing listing, CostProfile override) {
        return new PricingRequest(listing.getShop().getId(), priceOf(listing), listing.getProduct().getCostOfGoods(),
            override == null ? 0L : orZero(override.getShippingCost()), null, null,
            override == null ? 0L : orZero(override.getAdCostPerOrder()), null, null, properties.targetMarginPct());
    }

    private static ProductProfitRow row(ProductListing listing, CostProfile override, PricingResponse pricing) {
        Product product = listing.getProduct();
        Shop shop = listing.getShop();
        return new ProductProfitRow(product.getId(), product.getName(), product.getSku(), shop.getId(),
            shop.getShopName(), shop.getChannel().toJson(), priceOf(listing), product.getCostOfGoods(),
            override == null ? 0L : orZero(override.getShippingCost()),
            override == null ? 0L : orZero(override.getAdCostPerOrder()),
            pricing == null ? null : pricing.breakdown().profitAfterAds(),
            pricing == null ? null : pricing.breakdown().profitAfterAdsPct(),
            pricing == null ? null : pricing.breakevenPrice(),
            pricing == null ? List.of() : pricing.missingFeeTypes());
    }

    private static Long priceOf(ProductListing listing) {
        Long channelPrice = listing.getChannelPrice();
        Long price = channelPrice != null && channelPrice > 0 ? channelPrice : listing.getProduct().getPrice();
        return price != null && price > 0 ? price : null;
    }

    private static String key(ProductListing listing) {
        return key(listing.getProduct().getId(), listing.getShop().getId());
    }

    private static String key(UUID productId, UUID shopId) {
        return productId + ":" + shopId;
    }

    private static long orZero(Long value) {
        return value == null ? 0L : value;
    }
}
