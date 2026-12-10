package omniseller.omniseller_be.shop.controller;

import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.shop.dto.request.ShopRequest;
import omniseller.omniseller_be.shop.dto.response.ShopResponse;
import omniseller.omniseller_be.shop.dto.response.SyncJobResponse;
import omniseller.omniseller_be.shop.service.ShopService;
import omniseller.omniseller_be.shop.service.SyncJobService;
import omniseller.omniseller_be.common.security.RequiresFeature;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequiresFeature("workspace")
@RequestMapping("/api/workspaces/{workspaceId}/shops")
public class ShopController {

    private final ShopService shopService;
    private final SyncJobService syncJobService;

    public ShopController(ShopService shopService, SyncJobService syncJobService) {
        this.shopService = shopService;
        this.syncJobService = syncJobService;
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
        return ApiResponse.ok(syncJobService.requestSync(workspaceId, shopId));
    }

    @PostMapping(value = "/{shopId}/imports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<SyncJobResponse> importFile(@PathVariable UUID workspaceId,
                                                   @PathVariable UUID shopId,
                                                   @RequestParam(value = "reportType", required = false) String reportType,
                                                   @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(syncJobService.importFile(workspaceId, shopId, reportType, file));
    }

    @GetMapping("/{shopId}/sync-jobs")
    public ApiResponse<List<SyncJobResponse>> listSyncJobs(@PathVariable UUID workspaceId,
                                                           @PathVariable UUID shopId) {
        return ApiResponse.ok(syncJobService.listJobs(workspaceId, shopId));
    }

    @GetMapping("/{shopId}/sync-jobs/{jobId}")
    public ApiResponse<SyncJobResponse> getSyncJob(@PathVariable UUID workspaceId,
                                                   @PathVariable UUID shopId,
                                                   @PathVariable Long jobId) {
        return ApiResponse.ok(syncJobService.getJob(workspaceId, shopId, jobId));
    }

    @PostMapping("/{shopId}/reconnect")
    public ApiResponse<ShopResponse> reconnectShop(@PathVariable UUID workspaceId,
                                                    @PathVariable UUID shopId) {
        return ApiResponse.ok(shopService.reconnectShop(workspaceId, shopId));
    }
}
