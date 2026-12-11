package omniseller.omniseller_be.ai.controller;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import omniseller.omniseller_be.ai.dto.cost.AiCostReport;
import omniseller.omniseller_be.ai.service.AiCostService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.CurrentUser;
import omniseller.omniseller_be.common.security.FeatureExempt;
import omniseller.omniseller_be.common.security.JwtClaims;
import omniseller.omniseller_be.common.service.PlatformAdminService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@FeatureExempt("22.11 platform admin tool, not a workspace feature")
@RequestMapping("/api/admin/ai-costs")
public class AiCostAdminController {

    private final AiCostService aiCostService;
    private final PlatformAdminService platformAdminService;

    public AiCostAdminController(AiCostService aiCostService, PlatformAdminService platformAdminService) {
        this.aiCostService = aiCostService;
        this.platformAdminService = platformAdminService;
    }

    @GetMapping
    public ApiResponse<AiCostReport> report(@RequestParam(defaultValue = "30") @Min(1) @Max(90) int days,
                                            @CurrentUser JwtClaims claims) {
        platformAdminService.requirePlatformAdmin(claims.userId());
        return ApiResponse.ok(aiCostService.report(days));
    }
}
