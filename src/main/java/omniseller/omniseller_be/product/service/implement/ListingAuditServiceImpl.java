package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.common.dto.ContentRuleHit;
import omniseller.omniseller_be.common.service.ContentRuleScanner;
import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.product.config.ProductProperties;
import omniseller.omniseller_be.product.dto.request.ListingDraftRequest;
import omniseller.omniseller_be.product.dto.response.ListingAuditReport;
import omniseller.omniseller_be.product.dto.response.ListingAuditRow;
import omniseller.omniseller_be.product.dto.response.ListingCheckResponse;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.entity.ProductListing;
import omniseller.omniseller_be.product.repository.ProductListingRepository;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.ListingAuditService;
import omniseller.omniseller_be.product.service.ListingCheckService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ListingAuditServiceImpl implements ListingAuditService {

    private static final UUID NO_SHOP = new UUID(0L, 0L);
    private static final String CRITICAL = "critical";
    private static final String WARNING = "warning";
    private static final String FAIL = "fail";
    private static final int MAX_HITS = 10;

    private final ProductListingRepository listingRepository;
    private final ProductRepository productRepository;
    private final ListingCheckService listingCheckService;
    private final ContentRuleScanner ruleScanner;
    private final PermissionEvaluator permissionEvaluator;
    private final ProductProperties properties;

    public ListingAuditServiceImpl(ProductListingRepository listingRepository,
                                   ProductRepository productRepository,
                                   ListingCheckService listingCheckService,
                                   ContentRuleScanner ruleScanner,
                                   PermissionEvaluator permissionEvaluator,
                                   ProductProperties properties) {
        this.listingRepository = listingRepository;
        this.productRepository = productRepository;
        this.listingCheckService = listingCheckService;
        this.ruleScanner = ruleScanner;
        this.permissionEvaluator = permissionEvaluator;
        this.properties = properties;
    }

    @Override
    public ListingAuditReport audit(UUID workspaceId) {
        Optional<Set<UUID>> scope = permissionEvaluator.shopScope();
        Collection<UUID> shopIds = scope.isEmpty() || scope.get().isEmpty() ? List.of(NO_SHOP) : scope.get();
        List<ProductListing> listings = listingRepository.findWithProductAndShop(workspaceId, scope.isPresent(),
            shopIds, PageRequest.of(0, properties.listingScanMax() + 1));
        boolean truncated = listings.size() > properties.listingScanMax();
        if (truncated) {
            listings = listings.subList(0, properties.listingScanMax());
        }
        Map<String, List<ProductListing>> groups = new LinkedHashMap<>();
        for (ProductListing listing : listings) {
            groups.computeIfAbsent(listing.getProduct().getId() + ":" + listing.getShop().getChannel().toJson(),
                key -> new ArrayList<>()).add(listing);
        }
        String rulesVersion = null;
        List<ListingAuditRow> rows = new ArrayList<>();
        for (List<ProductListing> group : groups.values()) {
            Product product = group.get(0).getProduct();
            String channel = group.get(0).getShop().getChannel().toJson();
            ListingCheckResponse check = listingCheckService.evaluate(new ListingDraftRequest(product.getName(),
                product.getDescription(), product.getCategoryPath(), product.getTags(), product.getImages(), channel));
            rulesVersion = check.rulesVersion();
            List<ContentRuleHit> hits = ruleScanner.scan(text(product), channel);
            int critical = (int) hits.stream().filter(hit -> CRITICAL.equals(hit.severity())).count();
            int warning = (int) hits.stream().filter(hit -> WARNING.equals(hit.severity())).count();
            boolean needsFix = critical > 0 || check.score() < properties.listingPassScore()
                || check.criteria().stream().anyMatch(criterion -> FAIL.equals(criterion.status()));
            rows.add(new ListingAuditRow(product.getId(), product.getName(), product.getSku(), channel,
                group.stream().map(listing -> listing.getShop().getShopName()).distinct().toList(), check.score(),
                check.criteria(), critical, warning, hits.stream().limit(MAX_HITS).toList(), needsFix));
        }
        rows.sort(Comparator.comparingInt(ListingAuditRow::criticalRuleCount).reversed()
            .thenComparingInt(ListingAuditRow::score));
        Integer average = rows.isEmpty() ? null
            : (int) Math.round(rows.stream().mapToInt(ListingAuditRow::score).average().orElse(0));
        return new ListingAuditReport(rows, average, (int) rows.stream().filter(ListingAuditRow::needsFix).count(),
            (int) rows.stream().filter(row -> row.criticalRuleCount() > 0).count(),
            productRepository.countUnlisted(workspaceId), truncated, rulesVersion, properties.listingPassScore());
    }

    private static String text(Product product) {
        String name = product.getName() == null ? "" : product.getName();
        return product.getDescription() == null || product.getDescription().isBlank() ? name
            : name + "\n" + product.getDescription();
    }
}
