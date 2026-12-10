package omniseller.omniseller_be.content.service.implement;

import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.content.dto.response.ContentCheckResponse;
import omniseller.omniseller_be.content.entity.ContentCheck;
import omniseller.omniseller_be.content.entity.RulePack;
import omniseller.omniseller_be.content.enums.CheckResult;
import omniseller.omniseller_be.content.repository.ContentCheckRepository;
import omniseller.omniseller_be.content.repository.RulePackRepository;
import omniseller.omniseller_be.content.service.ContentCheckService;
import omniseller.omniseller_be.product.entity.ProductListing;
import omniseller.omniseller_be.product.repository.ProductListingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
public class ContentCheckServiceImpl implements ContentCheckService {

    private final ContentCheckRepository contentCheckRepository;
    private final ProductListingRepository productListingRepository;
    private final RulePackRepository rulePackRepository;
    private final FeatureGateService featureGateService;
    private final PermissionEvaluator permissionEvaluator;

    public ContentCheckServiceImpl(ContentCheckRepository contentCheckRepository,
                                   ProductListingRepository productListingRepository,
                                   RulePackRepository rulePackRepository,
                                   FeatureGateService featureGateService,
                                   PermissionEvaluator permissionEvaluator) {
        this.contentCheckRepository = contentCheckRepository;
        this.productListingRepository = productListingRepository;
        this.rulePackRepository = rulePackRepository;
        this.featureGateService = featureGateService;
        this.permissionEvaluator = permissionEvaluator;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContentCheckResponse> getByWorkspace(UUID workspaceId) {
        featureGateService.requireFeature(workspaceId, "content_check");
        return permissionEvaluator.visible(contentCheckRepository.findByProductListingProductWorkspaceId(workspaceId),
                ContentCheckServiceImpl::shopOf).stream()
            .map(this::toResponse)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContentCheckResponse> getByProductListing(UUID workspaceId, UUID productListingId) {
        featureGateService.requireFeature(workspaceId, "content_check");
        return permissionEvaluator.visible(contentCheckRepository.findByProductListingId(productListingId).stream()
                .filter(check -> check.getProductListing().getProduct().getWorkspace().getId().equals(workspaceId))
                .toList(), ContentCheckServiceImpl::shopOf).stream()
            .map(this::toResponse)
            .toList();
    }

    @Override
    public ContentCheckResponse triggerCheck(UUID workspaceId, UUID productListingId) {
        featureGateService.requireFeature(workspaceId, "content_check");
        ProductListing listing = productListingRepository.findByIdAndWorkspaceId(productListingId, workspaceId)
            .orElseThrow(() -> new NotFoundException("Product listing not found"));
        permissionEvaluator.requireShop(listing.getShop().getId());

        RulePack rulePack = rulePackRepository.findAll().stream().findFirst()
            .orElseThrow(() -> new NotFoundException("No rule pack configured"));

        ContentCheck check = new ContentCheck();
        check.setProductListing(listing);
        check.setRulePack(rulePack);
        check.setScore((short) 4);
        check.setMaxScore((short) 5);
        check.setBannedWordsResult(CheckResult.PASS);
        check.setBannedWordsDetail(Map.of());
        check.setTitleLengthResult(CheckResult.PASS);
        check.setSeoKeywordsResult(CheckResult.WARNING);
        check.setSeoKeywordsDetail(Map.of("missing", List.of("cối thủy tinh", "sạc type-C")));
        check.setListingRulesResult(CheckResult.PASS);
        check.setFormattingResult(CheckResult.PASS);
        check.setCheckedAt(Instant.now());

        return toResponse(contentCheckRepository.save(check));
    }

    private static UUID shopOf(ContentCheck check) {
        return check.getProductListing().getShop().getId();
    }

    private ContentCheckResponse toResponse(ContentCheck c) {
        return new ContentCheckResponse(
            c.getId(),
            c.getProductListing().getId(),
            c.getScore(),
            c.getMaxScore(),
            c.getBannedWordsResult().name().toLowerCase(),
            c.getBannedWordsDetail(),
            c.getTitleLengthResult().name().toLowerCase(),
            c.getSeoKeywordsResult().name().toLowerCase(),
            c.getSeoKeywordsDetail(),
            c.getListingRulesResult().name().toLowerCase(),
            c.getFormattingResult().name().toLowerCase(),
            c.getCheckedAt()
        );
    }
}
