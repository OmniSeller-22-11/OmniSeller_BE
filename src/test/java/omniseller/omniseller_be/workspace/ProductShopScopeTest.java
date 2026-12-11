package omniseller.omniseller_be.workspace;

import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.AuditRecorder;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.repository.ProductListingRepository;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.implement.ProductServiceImpl;
import omniseller.omniseller_be.product.enums.ProductStatus;
import omniseller.omniseller_be.product.enums.StockStatus;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductShopScopeTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SHOP_A = UUID.randomUUID();
    private static final UUID SHOP_B = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();

    private final ProductRepository products = mock(ProductRepository.class);
    private final ProductListingRepository listings = mock(ProductListingRepository.class);
    private final ProductServiceImpl service = new ProductServiceImpl(products, listings, mock(WorkspaceRepository.class),
        mock(FeatureGateService.class), new PermissionEvaluatorImpl(), mock(AuditRecorder.class));

    @BeforeEach
    void setUp() {
        when(products.search(any(), anyString(), anyBoolean(), anyCollection(), anyBoolean(), any())).thenReturn(Page.empty());
        Workspace workspace = new Workspace();
        workspace.setId(WORKSPACE_ID);
        Product product = new Product();
        product.setId(PRODUCT_ID);
        product.setWorkspace(workspace);
        product.setSku("SKU-1");
        product.setName("Bình");
        product.setPrice(100_000L);
        product.setStock(5);
        product.setImages(List.of());
        product.setTags(List.of());
        product.setStatus(ProductStatus.ACTIVE);
        product.setStockStatus(StockStatus.SAFE);
        product.setCreatedAt(Instant.now());
        product.setUpdatedAt(Instant.now());
        when(products.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
    }

    @AfterEach
    void clear() {
        WorkspaceAccessHolder.clear();
    }

    @Test
    void ownerSeesEveryProductAndSearchesNameOrSku() {
        AccessFixtures.owner(WORKSPACE_ID, UUID.randomUUID());

        service.getProducts(WORKSPACE_ID, " Bình ", null, PageRequest.of(0, 20));

        verify(products).search(eq(WORKSPACE_ID), eq("bình"), eq(false), anyCollection(), eq(false), any());
    }

    @Test
    void scopedStaffListOnlyCoversTheirShopsPlusUnlistedProducts() {
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(SHOP_A), Map.of());

        service.getProducts(WORKSPACE_ID, null, null, PageRequest.of(0, 20));

        verify(products).search(eq(WORKSPACE_ID), eq(""), eq(true), eq(Set.of(SHOP_A)), eq(true), any());
    }

    @Test
    void shopFilterKeepsOnlyProductsListedThere() {
        AccessFixtures.owner(WORKSPACE_ID, UUID.randomUUID());

        service.getProducts(WORKSPACE_ID, null, SHOP_B, PageRequest.of(0, 20));

        verify(products).search(eq(WORKSPACE_ID), eq(""), eq(true), eq(List.of(SHOP_B)), eq(false), any());
    }

    @Test
    void staffCannotFilterByAShopTheyWereNotGiven() {
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(SHOP_A), Map.of());

        assertThrows(ForbiddenException.class, () -> service.getProducts(WORKSPACE_ID, null, SHOP_B, PageRequest.of(0, 20)));
    }

    @Test
    void staffCannotOpenAProductSoldOnlyInAnotherShop() {
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(SHOP_A), Map.of());
        when(listings.findShopIdsByProductId(PRODUCT_ID)).thenReturn(List.of(SHOP_B));

        assertThrows(ForbiddenException.class, () -> service.getProduct(WORKSPACE_ID, PRODUCT_ID));
        assertThrows(ForbiddenException.class, () -> service.deleteProduct(WORKSPACE_ID, PRODUCT_ID));
    }

    @Test
    void staffCanOpenProductsOfTheirShopOrNotListedYet() {
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(SHOP_A), Map.of());
        when(listings.findShopIdsByProductId(PRODUCT_ID)).thenReturn(List.of(SHOP_A, SHOP_B), List.of());

        assertEquals(PRODUCT_ID, service.getProduct(WORKSPACE_ID, PRODUCT_ID).id());
        assertEquals(PRODUCT_ID, service.getProduct(WORKSPACE_ID, PRODUCT_ID).id());
    }
}
