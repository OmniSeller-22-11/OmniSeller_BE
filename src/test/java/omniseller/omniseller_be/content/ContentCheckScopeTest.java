package omniseller.omniseller_be.content;

import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.content.entity.ContentCheck;
import omniseller.omniseller_be.content.enums.CheckResult;
import omniseller.omniseller_be.content.repository.ContentCheckRepository;
import omniseller.omniseller_be.content.repository.RulePackRepository;
import omniseller.omniseller_be.content.service.implement.ContentCheckServiceImpl;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.entity.ProductListing;
import omniseller.omniseller_be.product.repository.ProductListingRepository;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.workspace.AccessFixtures;
import omniseller.omniseller_be.workspace.entity.Workspace;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContentCheckScopeTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SHOP_A = UUID.randomUUID();
    private static final UUID SHOP_B = UUID.randomUUID();

    private final ContentCheckRepository checks = mock(ContentCheckRepository.class);
    private final ProductListingRepository listings = mock(ProductListingRepository.class);
    private final ContentCheckServiceImpl service = new ContentCheckServiceImpl(checks, listings,
        mock(RulePackRepository.class), mock(FeatureGateService.class), new PermissionEvaluatorImpl());

    @AfterEach
    void clear() {
        WorkspaceAccessHolder.clear();
    }

    @Test
    void staffSeeAndRunChecksOnlyForTheirShops() {
        ProductListing mine = listing(SHOP_A);
        ProductListing other = listing(SHOP_B);
        when(checks.findByProductListingProductWorkspaceId(WORKSPACE_ID)).thenReturn(List.of(check(mine), check(other)));
        when(listings.findByIdAndWorkspaceId(other.getId(), WORKSPACE_ID)).thenReturn(Optional.of(other));
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(SHOP_A), Map.of());

        assertEquals(List.of(mine.getId()),
            service.getByWorkspace(WORKSPACE_ID).stream().map(response -> response.productListingId()).toList());
        assertThrows(ForbiddenException.class, () -> service.triggerCheck(WORKSPACE_ID, other.getId()));
    }

    private static ProductListing listing(UUID shopId) {
        Workspace workspace = new Workspace();
        workspace.setId(WORKSPACE_ID);
        Product product = new Product();
        product.setWorkspace(workspace);
        Shop shop = new Shop();
        shop.setId(shopId);
        ProductListing listing = new ProductListing();
        listing.setId(UUID.randomUUID());
        listing.setProduct(product);
        listing.setShop(shop);
        return listing;
    }

    private static ContentCheck check(ProductListing listing) {
        ContentCheck check = new ContentCheck();
        check.setId(UUID.randomUUID());
        check.setProductListing(listing);
        check.setScore((short) 3);
        check.setMaxScore((short) 5);
        check.setBannedWordsResult(CheckResult.PASS);
        check.setTitleLengthResult(CheckResult.PASS);
        check.setSeoKeywordsResult(CheckResult.PASS);
        check.setListingRulesResult(CheckResult.PASS);
        check.setFormattingResult(CheckResult.PASS);
        check.setCheckedAt(Instant.now());
        return check;
    }
}
