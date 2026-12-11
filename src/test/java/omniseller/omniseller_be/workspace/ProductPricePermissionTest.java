package omniseller.omniseller_be.workspace;

import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.security.WorkspaceAccess;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.AuditRecorder;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.product.dto.request.ProductRequest;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.repository.ProductListingRepository;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.implement.ProductServiceImpl;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductPricePermissionTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();

    private final ProductRepository products = mock(ProductRepository.class);
    private final AuditRecorder audit = mock(AuditRecorder.class);
    private final ProductServiceImpl service = new ProductServiceImpl(products, mock(ProductListingRepository.class), mock(WorkspaceRepository.class),
        mock(FeatureGateService.class), new PermissionEvaluatorImpl(), audit);
    private final Product product = new Product();

    @BeforeEach
    void setUp() {
        Workspace workspace = new Workspace();
        workspace.setId(WORKSPACE_ID);
        product.setId(PRODUCT_ID);
        product.setWorkspace(workspace);
        product.setSku("SKU-1");
        product.setName("Bình giữ nhiệt");
        product.setPrice(200_000L);
        product.setCostOfGoods(90_000L);
        product.setStock(10);
        product.setImages(List.of());
        product.setTags(List.of());
        when(products.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(products.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        WorkspaceAccessHolder.clear();
    }

    @Test
    void staffWithoutPriceEditCannotChangeThePriceThroughTheProductApi() {
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(),
            Map.of(PermissionModule.PRODUCT, new WorkspaceAccess.Grant(true, true),
                PermissionModule.PRICE, new WorkspaceAccess.Grant(true, false)));

        assertThatThrownBy(() -> service.updateProduct(WORKSPACE_ID, PRODUCT_ID, request(180_000L, "Bình giữ nhiệt")))
            .isInstanceOf(ForbiddenException.class);
        verify(products, never()).save(any());
    }

    @Test
    void staffCanEditOtherFieldsAndTheEditIsAudited() {
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(),
            Map.of(PermissionModule.PRODUCT, new WorkspaceAccess.Grant(true, true)));

        service.updateProduct(WORKSPACE_ID, PRODUCT_ID, request(200_000L, "Bình giữ nhiệt 900ml"));

        verify(audit).record(eq(WORKSPACE_ID), eq(ActionType.PRODUCT), any(), any(), any(), any());
        verify(audit, never()).record(eq(WORKSPACE_ID), eq(ActionType.PRICE), any(), any(), any(), any());
    }

    @Test
    void priceChangesByAllowedMembersAreAuditedWithBeforeAndAfter() {
        AccessFixtures.owner(WORKSPACE_ID, UUID.randomUUID());

        service.updateProduct(WORKSPACE_ID, PRODUCT_ID, request(180_000L, "Bình giữ nhiệt"));

        verify(audit).record(eq(WORKSPACE_ID), eq(ActionType.PRICE), any(), eq("Sửa giá SKU-1"),
            eq(prices(200_000L)), eq(prices(180_000L)));
    }

    private static Map<String, Object> prices(long price) {
        Map<String, Object> values = new java.util.LinkedHashMap<>();
        values.put("price", price);
        values.put("originalPrice", null);
        values.put("costOfGoods", 90_000L);
        return values;
    }

    private static ProductRequest request(long price, String name) {
        return new ProductRequest(name, null, null, null, price, null, 90_000L, 10, List.of(), List.of(), null);
    }
}
