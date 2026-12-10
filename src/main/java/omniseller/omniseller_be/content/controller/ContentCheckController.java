package omniseller.omniseller_be.content.controller;

import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.RequiresFeature;
import omniseller.omniseller_be.content.dto.request.ContentScanRequest;
import omniseller.omniseller_be.content.dto.response.ContentScanResponse;
import omniseller.omniseller_be.content.service.ContentScanService;
import omniseller.omniseller_be.product.dto.response.ListingAuditReport;
import omniseller.omniseller_be.product.service.ListingAuditService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiresFeature("content_check")
@RequestMapping("/api/workspaces/{workspaceId}/content-checks")
public class ContentCheckController {

    private final ContentScanService contentScanService;
    private final ListingAuditService listingAuditService;

    public ContentCheckController(ContentScanService contentScanService, ListingAuditService listingAuditService) {
        this.contentScanService = contentScanService;
        this.listingAuditService = listingAuditService;
    }

    @PostMapping("/scan")
    public ApiResponse<ContentScanResponse> scan(@PathVariable UUID workspaceId,
                                                 @Valid @RequestBody ContentScanRequest request) {
        return ApiResponse.ok(contentScanService.scan(workspaceId, request));
    }

    @GetMapping("/listings")
    public ApiResponse<ListingAuditReport> listings(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(listingAuditService.audit(workspaceId));
    }
}
