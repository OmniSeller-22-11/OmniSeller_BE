package omniseller.omniseller_be.product.service;

import omniseller.omniseller_be.product.dto.request.ProductRequest;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface ProductService {

    Page<ProductResponse> getProducts(UUID workspaceId, String search, Pageable pageable);

    Page<ProductResponse> getProducts(UUID workspaceId, String search, UUID shopId, Pageable pageable);

    ProductResponse getProduct(UUID workspaceId, UUID productId);

    ProductResponse createProduct(UUID workspaceId, ProductRequest request);

    ProductResponse updateProduct(UUID workspaceId, UUID productId, ProductRequest request);

    void deleteProduct(UUID workspaceId, UUID productId);
}
