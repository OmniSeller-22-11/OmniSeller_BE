package omniseller.omniseller_be.product.controller;

import omniseller.omniseller_be.common.security.RequiresFeature;
import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.product.dto.request.ProductRequest;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.service.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiresFeature("product")
@RequestMapping("/api/workspaces/{workspaceId}/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ApiResponse<Page<ProductResponse>> getProducts(
            @PathVariable UUID workspaceId,
            @RequestParam(required = false) String search,
            Pageable pageable) {
        return ApiResponse.ok(productService.getProducts(workspaceId, search, pageable));
    }

    @GetMapping("/{productId}")
    public ApiResponse<ProductResponse> getProduct(@PathVariable UUID workspaceId,
                                                    @PathVariable UUID productId) {
        return ApiResponse.ok(productService.getProduct(workspaceId, productId));
    }

    @PostMapping
    public ApiResponse<ProductResponse> createProduct(@PathVariable UUID workspaceId,
                                                       @Valid @RequestBody ProductRequest request) {
        return ApiResponse.ok(productService.createProduct(workspaceId, request));
    }

    @PutMapping("/{productId}")
    public ApiResponse<ProductResponse> updateProduct(@PathVariable UUID workspaceId,
                                                       @PathVariable UUID productId,
                                                       @Valid @RequestBody ProductRequest request) {
        return ApiResponse.ok(productService.updateProduct(workspaceId, productId, request));
    }

    @DeleteMapping("/{productId}")
    public ApiResponse<Void> deleteProduct(@PathVariable UUID workspaceId,
                                           @PathVariable UUID productId) {
        productService.deleteProduct(workspaceId, productId);
        return ApiResponse.ok(null);
    }
}
