package omniseller.omniseller_be.workspace.controller;

import jakarta.validation.Valid;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.workspace.dto.request.InviteMemberRequest;
import omniseller.omniseller_be.workspace.dto.request.UpdatePermissionRequest;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse;
import omniseller.omniseller_be.workspace.service.WorkspaceService;
import omniseller.omniseller_be.common.security.RequiresFeature;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiresFeature("workspace")
@RequestMapping("/api/workspaces/{workspaceId}/members")
public class WorkspaceController {

    private final WorkspaceService workspaceService;

    public WorkspaceController(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    @GetMapping
    public ApiResponse<List<MembershipResponse>> getMembers(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(workspaceService.getMembers(workspaceId));
    }

    @PostMapping("/invite")
    public ApiResponse<MembershipResponse> inviteMember(@PathVariable UUID workspaceId,
                                                         @Valid @RequestBody InviteMemberRequest request) {
        return ApiResponse.ok(workspaceService.inviteMember(workspaceId, request));
    }

    @PutMapping("/{membershipId}/permissions")
    public ApiResponse<MembershipResponse> updatePermissions(@PathVariable UUID workspaceId,
                                                             @PathVariable UUID membershipId,
                                                             @Valid @RequestBody UpdatePermissionRequest request) {
        return ApiResponse.ok(workspaceService.updatePermissions(workspaceId, membershipId, request));
    }

    @PostMapping("/{membershipId}/resend-invite")
    public ApiResponse<MembershipResponse> resendInvite(@PathVariable UUID workspaceId,
                                                        @PathVariable UUID membershipId) {
        return ApiResponse.ok(workspaceService.resendInvite(workspaceId, membershipId));
    }

    @DeleteMapping("/{membershipId}")
    public ApiResponse<Void> removeMember(@PathVariable UUID workspaceId,
                                           @PathVariable UUID membershipId) {
        workspaceService.removeMember(workspaceId, membershipId);
        return ApiResponse.ok(null);
    }
}
