package omniseller.omniseller_be.product.controller;

import omniseller.omniseller_be.common.security.RequiresFeature;
import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.order.dto.response.ProductOrderLineResponse;
import omniseller.omniseller_be.product.dto.request.ListingDraftRequest;
import omniseller.omniseller_be.product.dto.request.ProductRequest;
import omniseller.omniseller_be.product.dto.response.ListingCheckResponse;
import omniseller.omniseller_be.product.dto.response.ProductChannelResponse;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.service.ListingCheckService;
import omniseller.omniseller_be.product.service.ProductInsightService;
import omniseller.omniseller_be.product.service.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiresFeature("product")
@RequestMapping("/api/workspaces/{workspaceId}/products")
public class ProductController {

    private final ProductService productService;
    private final ListingCheckService listingCheckService;
    private final ProductInsightService productInsightService;

    public ProductController(ProductService productService, ListingCheckService listingCheckService,
                             ProductInsightService productInsightService) {
        this.productService = productService;
        this.listingCheckService = listingCheckService;
        this.productInsightService = productInsightService;
    }

    @PostMapping("/listing-check")
    public ApiResponse<ListingCheckResponse> checkDraft(@PathVariable UUID workspaceId,
                                                        @Valid @RequestBody ListingDraftRequest request) {
        return ApiResponse.ok(listingCheckService.evaluate(request));
    }

    @GetMapping("/{productId}/listing-check")
    public ApiResponse<ListingCheckResponse> checkListing(@PathVariable UUID workspaceId,
                                                          @PathVariable UUID productId,
                                                          @RequestParam(required = false) String channel) {
        return ApiResponse.ok(listingCheckService.check(workspaceId, productId, channel));
    }

    @GetMapping("/{productId}/channels")
    public ApiResponse<List<ProductChannelResponse>> getChannels(@PathVariable UUID workspaceId,
                                                                 @PathVariable UUID productId) {
        return ApiResponse.ok(productInsightService.getChannels(workspaceId, productId));
    }

    @GetMapping("/{productId}/recent-orders")
    public ApiResponse<List<ProductOrderLineResponse>> getRecentOrders(@PathVariable UUID workspaceId,
                                                                       @PathVariable UUID productId,
                                                                       @RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.ok(productInsightService.getRecentOrders(workspaceId, productId, limit));
    }

    @GetMapping
    public ApiResponse<Page<ProductResponse>> getProducts(
            @PathVariable UUID workspaceId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID shopId,
            Pageable pageable) {
        return ApiResponse.ok(productService.getProducts(workspaceId, search, shopId, pageable));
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
