package omniseller.omniseller_be.shop.controller;

import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.shop.dto.request.ShopRequest;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;
import omniseller.omniseller_be.shop.dto.response.SyncJobResponse;
import omniseller.omniseller_be.shop.service.ShopService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/shops")
public class ShopController {

    private final ShopService shopService;

    public ShopController(ShopService shopService) {
        this.shopService = shopService;
    }

    @GetMapping
    public ApiResponse<List<ShopResponse>> getShops(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(shopService.getShops(workspaceId));
    }

    @PostMapping
    public ApiResponse<ShopResponse> connectShop(@PathVariable UUID workspaceId,
                                                  @Valid @RequestBody ShopRequest request) {
        return ApiResponse.ok(shopService.connectShop(workspaceId, request));
    }

    @DeleteMapping("/{shopId}")
    public ApiResponse<Void> disconnectShop(@PathVariable UUID workspaceId,
                                            @PathVariable UUID shopId) {
        shopService.disconnectShop(workspaceId, shopId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{shopId}/sync")
    public ApiResponse<SyncJobResponse> triggerSync(@PathVariable UUID workspaceId,
                                                     @PathVariable UUID shopId) {
        return ApiResponse.ok(shopService.triggerSync(workspaceId, shopId));
    }

    @PostMapping("/{shopId}/reconnect")
    public ApiResponse<ShopResponse> reconnectShop(@PathVariable UUID workspaceId,
                                                    @PathVariable UUID shopId) {
        return ApiResponse.ok(shopService.reconnectShop(workspaceId, shopId));
    }
}
