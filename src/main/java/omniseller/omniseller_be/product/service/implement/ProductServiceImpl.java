package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.product.dto.request.ProductRequest;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.enums.ProductStatus;
import omniseller.omniseller_be.product.enums.StockStatus;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.product.service.ProductService;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final WorkspaceRepository workspaceRepository;
    private final FeatureGateService featureGateService;

    public ProductServiceImpl(ProductRepository productRepository,
                              WorkspaceRepository workspaceRepository,
                              FeatureGateService featureGateService) {
        this.productRepository = productRepository;
        this.workspaceRepository = workspaceRepository;
        this.featureGateService = featureGateService;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> getProducts(UUID workspaceId, String search, Pageable pageable) {
        featureGateService.requireFeature(workspaceId, "product");
        if (search != null && !search.isBlank()) {
            return productRepository.findByWorkspaceIdAndNameContainingIgnoreCase(workspaceId, search, pageable)
                .map(this::toResponse);
        }
        return productRepository.findByWorkspaceId(workspaceId, pageable)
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
        product.setUpdatedAt(Instant.now());

        return toResponse(productRepository.save(product));
    }

    @Override
    public ProductResponse updateProduct(UUID workspaceId, UUID productId, ProductRequest request) {
        featureGateService.requireFeature(workspaceId, "product");
        Product product = findProduct(workspaceId, productId);
        applyRequest(product, request);
        product.setUpdatedAt(Instant.now());
        return toResponse(productRepository.save(product));
    }

    @Override
    public void deleteProduct(UUID workspaceId, UUID productId) {
        featureGateService.requireFeature(workspaceId, "product");
        Product product = findProduct(workspaceId, productId);
        productRepository.delete(product);
    }

    private Product findProduct(UUID workspaceId, UUID productId) {
        Product product = productRepository.findById(productId)
            .orElseThrow(() -> new NotFoundException("Product not found"));
        if (!product.getWorkspace().getId().equals(workspaceId)) {
            throw new NotFoundException("Product not found in this workspace");
        }
        return product;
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
        product.setImages(request.images() != null ? request.images() : List.of());
        product.setTags(request.tags() != null ? request.tags() : List.of());
        product.setStatus(ProductStatus.ACTIVE);
        product.setStockStatus(request.stock() <= 0 ? StockStatus.OUT :
            request.stock() < 10 ? StockStatus.LOW : StockStatus.SAFE);
    }

    private ProductResponse toResponse(Product p) {
        return new ProductResponse(
            p.getId(), p.getSku(), p.getName(), p.getDescription(),
            p.getCategoryPath(), p.getBrand(), p.getImages(), p.getTags(),
            p.getPrice(), p.getOriginalPrice(), p.getCostOfGoods(),
            p.getStock(), p.getStockStatus().name().toLowerCase(),
            p.getStatus().name().toLowerCase(),
            p.getCreatedAt(), p.getUpdatedAt()
        );
    }
}
