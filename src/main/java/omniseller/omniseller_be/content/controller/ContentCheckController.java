package omniseller.omniseller_be.content.controller;

import omniseller.omniseller_be.common.security.RequiresFeature;
import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.content.dto.request.ContentCheckRequest;
import omniseller.omniseller_be.content.dto.request.ContentScanRequest;
import omniseller.omniseller_be.content.dto.response.ContentCheckResponse;
import omniseller.omniseller_be.content.dto.response.ContentScanResponse;
import omniseller.omniseller_be.content.service.ContentCheckService;
import omniseller.omniseller_be.content.service.ContentScanService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiresFeature("content_check")
@RequestMapping("/api/workspaces/{workspaceId}/content-checks")
public class ContentCheckController {

    private final ContentCheckService contentCheckService;
    private final ContentScanService contentScanService;

    public ContentCheckController(ContentCheckService contentCheckService, ContentScanService contentScanService) {
        this.contentCheckService = contentCheckService;
        this.contentScanService = contentScanService;
    }

    @PostMapping("/scan")
    public ApiResponse<ContentScanResponse> scan(@PathVariable UUID workspaceId,
                                                 @Valid @RequestBody ContentScanRequest request) {
        return ApiResponse.ok(contentScanService.scan(workspaceId, request));
    }

    @GetMapping
    public ApiResponse<List<ContentCheckResponse>> getByWorkspace(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(contentCheckService.getByWorkspace(workspaceId));
    }

    @GetMapping("/listing/{productListingId}")
    public ApiResponse<List<ContentCheckResponse>> getByProductListing(
            @PathVariable UUID workspaceId,
            @PathVariable UUID productListingId) {
        return ApiResponse.ok(contentCheckService.getByProductListing(workspaceId, productListingId));
    }

    @PostMapping
    public ApiResponse<ContentCheckResponse> triggerCheck(
            @PathVariable UUID workspaceId,
            @Valid @RequestBody ContentCheckRequest request) {
        return ApiResponse.ok(contentCheckService.triggerCheck(workspaceId, request.productListingId()));
    }
}
