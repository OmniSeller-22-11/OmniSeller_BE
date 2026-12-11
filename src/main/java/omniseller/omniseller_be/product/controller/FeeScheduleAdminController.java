package omniseller.omniseller_be.product.controller;

import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.CurrentUser;
import omniseller.omniseller_be.common.security.JwtClaims;
import omniseller.omniseller_be.common.service.PlatformAdminService;
import omniseller.omniseller_be.product.dto.request.FeeScheduleRequest;
import omniseller.omniseller_be.product.dto.response.FeeScheduleResponse;
import omniseller.omniseller_be.product.service.FeeScheduleService;
import omniseller.omniseller_be.common.security.FeatureExempt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@FeatureExempt("22.11 platform admin tool, not a workspace feature")
@RequestMapping("/api/admin/fee-schedules")
public class FeeScheduleAdminController {

    private final FeeScheduleService feeScheduleService;
    private final PlatformAdminService platformAdminService;

    public FeeScheduleAdminController(FeeScheduleService feeScheduleService,
                                      PlatformAdminService platformAdminService) {
        this.feeScheduleService = feeScheduleService;
        this.platformAdminService = platformAdminService;
    }

    @GetMapping
    public ApiResponse<List<FeeScheduleResponse>> list(@CurrentUser JwtClaims claims) {
        platformAdminService.requirePlatformAdmin(claims.userId());
        return ApiResponse.ok(feeScheduleService.list());
    }

    @PostMapping
    public ApiResponse<FeeScheduleResponse> create(@CurrentUser JwtClaims claims,
                                                   @Valid @RequestBody FeeScheduleRequest request) {
        platformAdminService.requirePlatformAdmin(claims.userId());
        return ApiResponse.ok(feeScheduleService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<FeeScheduleResponse> update(@CurrentUser JwtClaims claims, @PathVariable Long id,
                                                   @Valid @RequestBody FeeScheduleRequest request) {
        platformAdminService.requirePlatformAdmin(claims.userId());
        return ApiResponse.ok(feeScheduleService.update(id, request));
    }
}
