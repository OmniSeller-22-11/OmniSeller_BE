package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.workspace.enums.PermissionModule;
import omniseller.omniseller_be.audit.enums.ActionType;
import omniseller.omniseller_be.common.service.AuditRecorder;
import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.product.dto.request.ProductRequest;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.enums.ProductStatus;
import omniseller.omniseller_be.product.enums.StockStatus;
import omniseller.omniseller_be.product.repository.ProductListingRepository;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class ProductServiceImpl implements ProductService {

    private static final String PRODUCT_CREATED = "Tạo sản phẩm ";
    private static final String PRODUCT_UPDATED = "Sửa sản phẩm ";
    private static final String PRODUCT_DELETED = "Xoá sản phẩm ";
    private static final String PRICE_CHANGED = "Sửa giá ";
    private static final UUID NO_SHOP = new UUID(0L, 0L);

    private final ProductRepository productRepository;
    private final ProductListingRepository productListingRepository;
    private final WorkspaceRepository workspaceRepository;
    private final FeatureGateService featureGateService;
    private final PermissionEvaluator permissionEvaluator;
    private final AuditRecorder auditRecorder;

    public ProductServiceImpl(ProductRepository productRepository,
                              ProductListingRepository productListingRepository,
                              WorkspaceRepository workspaceRepository,
                              FeatureGateService featureGateService,
                              PermissionEvaluator permissionEvaluator,
                              AuditRecorder auditRecorder) {
        this.auditRecorder = auditRecorder;
        this.permissionEvaluator = permissionEvaluator;
        this.productRepository = productRepository;
        this.productListingRepository = productListingRepository;
        this.workspaceRepository = workspaceRepository;
        this.featureGateService = featureGateService;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> getProducts(UUID workspaceId, String search, Pageable pageable) {
        return getProducts(workspaceId, search, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> getProducts(UUID workspaceId, String search, UUID shopId, Pageable pageable) {
        featureGateService.requireFeature(workspaceId, "product");
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        Optional<Set<UUID>> scope = permissionEvaluator.shopScope();
        boolean restrict;
        boolean includeUnlisted;
        Collection<UUID> shopIds;
        if (shopId != null) {
            permissionEvaluator.requireShop(shopId);
            restrict = true;
            includeUnlisted = false;
            shopIds = List.of(shopId);
        } else if (scope.isPresent()) {
            restrict = true;
            includeUnlisted = true;
            shopIds = scope.get().isEmpty() ? List.of(NO_SHOP) : scope.get();
        } else {
            restrict = false;
            includeUnlisted = false;
            shopIds = List.of(NO_SHOP);
        }
        return productRepository.search(workspaceId, term, restrict, shopIds, includeUnlisted, pageable)
            .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getProduct(UUID workspaceId, UUID productId) {
        featureGateService.requireFeature(workspaceId, "product");
        return toResponse(findProduct(workspaceId, productId));
    }

    @Override
    public ProductResponse createProduct(UUID workspaceId, ProductRequest request) {
        featureGateService.requireFeature(workspaceId, "product");
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found"));

        Product product = new Product();
        product.setWorkspace(workspace);
        product.setSku("SKU-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        applyRequest(product, request);
        product.setCreatedAt(Instant.now());
        auditRecorder.record(workspaceId, ActionType.PRODUCT, null, PRODUCT_CREATED + request.name(), null,
            snapshot(product));
        product.setUpdatedAt(Instant.now());

        return toResponse(productRepository.save(product));
    }

    @Override
    public ProductResponse updateProduct(UUID workspaceId, UUID productId, ProductRequest request) {
        featureGateService.requireFeature(workspaceId, "product");
        Product product = findProduct(workspaceId, productId);
        Map<String, Object> pricesBefore = prices(product);
        Map<String, Object> before = snapshot(product);
        applyRequest(product, request);
        Map<String, Object> pricesAfter = prices(product);
        if (!pricesBefore.equals(pricesAfter)) {
            permissionEvaluator.require(PermissionModule.PRICE, true);
            auditRecorder.record(workspaceId, ActionType.PRICE, null, PRICE_CHANGED + product.getSku(), pricesBefore,
                pricesAfter);
        }
        Map<String, Object> after = snapshot(product);
        if (!before.equals(after)) {
            auditRecorder.record(workspaceId, ActionType.PRODUCT, null, PRODUCT_UPDATED + product.getSku(), before,
                after);
        }
        product.setUpdatedAt(Instant.now());
        return toResponse(productRepository.save(product));
    }

    @Override
    public void deleteProduct(UUID workspaceId, UUID productId) {
        featureGateService.requireFeature(workspaceId, "product");
        Product product = findProduct(workspaceId, productId);
        auditRecorder.record(workspaceId, ActionType.PRODUCT, null, PRODUCT_DELETED + product.getSku(),
            snapshot(product), null);
        productRepository.delete(product);
    }

    private Product findProduct(UUID workspaceId, UUID productId) {
        Product product = productRepository.findById(productId)
            .orElseThrow(() -> new NotFoundException("Product not found"));
        if (!product.getWorkspace().getId().equals(workspaceId)) {
            throw new NotFoundException("Product not found in this workspace");
        }
        if (permissionEvaluator.shopScope().isPresent()) {
            List<UUID> shops = productListingRepository.findShopIdsByProductId(productId);
            if (!shops.isEmpty() && shops.stream().noneMatch(permissionEvaluator::canSeeShop)) {
                throw new ForbiddenException("Bạn chưa được giao gian hàng bán sản phẩm này");
            }
        }
        return product;
    }

    private static Map<String, Object> prices(Product product) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("price", product.getPrice());
        values.put("originalPrice", product.getOriginalPrice());
        values.put("costOfGoods", product.getCostOfGoods());
        return values;
    }

    private static Map<String, Object> snapshot(Product product) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("name", product.getName());
        values.put("description", product.getDescription());
        values.put("categoryPath", product.getCategoryPath());
        values.put("brand", product.getBrand());
        values.put("stock", product.getStock());
        values.put("leadTimeDays", product.getLeadTimeDays());
        values.put("images", product.getImages() == null ? List.of() : List.copyOf(product.getImages()));
        values.put("tags", product.getTags() == null ? List.of() : List.copyOf(product.getTags()));
        return values;
    }

    private void applyRequest(Product product, ProductRequest request) {
        product.setName(request.name());
        product.setDescription(request.description());
        product.setCategoryPath(request.categoryPath());
        product.setBrand(request.brand());
        product.setPrice(request.price());
        product.setOriginalPrice(request.originalPrice());
        product.setCostOfGoods(request.costOfGoods());
        product.setStock(request.stock());
        product.setLeadTimeDays(request.leadTimeDays());
        product.setImages(request.images() != null ? request.images() : List.of());
        product.setTags(request.tags() != null ? request.tags() : List.of());
        product.setStatus(ProductStatus.ACTIVE);
        product.setStockStatus(StockStatus.forQuantity(request.stock()));
    }

    private ProductResponse toResponse(Product p) {
        return new ProductResponse(
            p.getId(), p.getSku(), p.getName(), p.getDescription(),
            p.getCategoryPath(), p.getBrand(), p.getImages(), p.getTags(),
            p.getPrice(), p.getOriginalPrice(), p.getCostOfGoods(),
            p.getStock(), p.getStockStatus().name().toLowerCase(),
            p.getStatus().name().toLowerCase(),
            p.getCreatedAt(), p.getUpdatedAt(), p.getLeadTimeDays()
        );
    }
}
