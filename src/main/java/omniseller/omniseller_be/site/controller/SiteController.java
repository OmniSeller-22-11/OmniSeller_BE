package omniseller.omniseller_be.site.controller;

import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.CurrentUser;
import omniseller.omniseller_be.common.security.JwtClaims;
import omniseller.omniseller_be.site.dto.request.PublishSiteRequest;
import omniseller.omniseller_be.site.dto.request.SiteDraftRequest;
import omniseller.omniseller_be.site.dto.response.SiteAssetFile;
import omniseller.omniseller_be.site.dto.response.SiteAssetResponse;
import omniseller.omniseller_be.site.dto.response.SiteContentResponse;
import omniseller.omniseller_be.site.dto.response.SiteRevisionResponse;
import omniseller.omniseller_be.site.service.SiteAssetService;
import omniseller.omniseller_be.site.service.SiteContentService;
import omniseller.omniseller_be.common.security.FeatureExempt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@RestController
@FeatureExempt("Public marketing content edited by 22.11 admins")
@RequestMapping("/api/site")
public class SiteController {

    private static final String NO_SNIFF_HEADER = "X-Content-Type-Options";
    private static final String NO_SNIFF_VALUE = "nosniff";

    private final SiteContentService siteContentService;
    private final SiteAssetService siteAssetService;
    private final CacheControl contentCache;
    private final CacheControl assetCache;

    public SiteController(SiteContentService siteContentService,
                          SiteAssetService siteAssetService,
                          @Value("${app.site.content-cache-seconds}") long contentCacheSeconds,
                          @Value("${app.site.asset-cache-days}") long assetCacheDays) {
        this.siteContentService = siteContentService;
        this.siteAssetService = siteAssetService;
        this.contentCache = CacheControl.maxAge(Duration.ofSeconds(contentCacheSeconds)).cachePublic();
        this.assetCache = CacheControl.maxAge(Duration.ofDays(assetCacheDays)).cachePublic().immutable();
    }

    @GetMapping("/content")
    public ResponseEntity<ApiResponse<SiteContentResponse>> getPublishedContent() {
        return ResponseEntity.ok().cacheControl(contentCache).body(ApiResponse.ok(siteContentService.getPublished()));
    }

    @GetMapping("/assets/{assetId}")
    public ResponseEntity<byte[]> getAsset(@PathVariable UUID assetId) {
        SiteAssetFile file = siteAssetService.getAsset(assetId);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(file.contentType()))
            .cacheControl(assetCache)
            .header(NO_SNIFF_HEADER, NO_SNIFF_VALUE)
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
            .body(file.data());
    }

    @GetMapping("/admin/draft")
    public ResponseEntity<ApiResponse<SiteContentResponse>> getDraft(@CurrentUser JwtClaims claims) {
        return ResponseEntity.ok(ApiResponse.ok(siteContentService.getDraft(claims.userId())));
    }

    @PutMapping("/admin/draft")
    public ResponseEntity<ApiResponse<SiteContentResponse>> saveDraft(@CurrentUser JwtClaims claims,
                                                                      @Valid @RequestBody SiteDraftRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(siteContentService.saveDraft(claims.userId(), request.content())));
    }

    @PostMapping("/admin/publish")
    public ResponseEntity<ApiResponse<SiteContentResponse>> publish(@CurrentUser JwtClaims claims,
                                                                    @Valid @RequestBody PublishSiteRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(siteContentService.publish(claims.userId(), request.note())));
    }

    @GetMapping("/admin/revisions")
    public ResponseEntity<ApiResponse<List<SiteRevisionResponse>>> listRevisions(@CurrentUser JwtClaims claims) {
        return ResponseEntity.ok(ApiResponse.ok(siteContentService.listRevisions(claims.userId())));
    }

    @PostMapping("/admin/revisions/{revisionId}/restore")
    public ResponseEntity<ApiResponse<SiteContentResponse>> restoreRevision(@CurrentUser JwtClaims claims,
                                                                            @PathVariable UUID revisionId) {
        return ResponseEntity.ok(ApiResponse.ok(siteContentService.restoreRevision(claims.userId(), revisionId)));
    }

    @PostMapping(value = "/admin/assets", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<SiteAssetResponse>> uploadAsset(@CurrentUser JwtClaims claims,
                                                                      @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.created(siteAssetService.upload(claims.userId(), file)));
    }
}
