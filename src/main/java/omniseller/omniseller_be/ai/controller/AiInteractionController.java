package omniseller.omniseller_be.ai.controller;

import jakarta.validation.Valid;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.service.AiInteractionService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.dto.PageResponse;
import omniseller.omniseller_be.common.security.CurrentUser;
import omniseller.omniseller_be.common.security.JwtClaims;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
public class AiInteractionController {

    private final AiInteractionService aiInteractionService;
    private final MembershipRepository membershipRepository;

    public AiInteractionController(AiInteractionService aiInteractionService,
                                    MembershipRepository membershipRepository) {
        this.aiInteractionService = aiInteractionService;
        this.membershipRepository = membershipRepository;
    }

    @PostMapping("/api/workspaces/{workspaceId}/ai/ask")
    public ApiResponse<AiInteractionResponse> askAi(
            @PathVariable UUID workspaceId,
            @CurrentUser JwtClaims claims,
            @Valid @RequestBody AiInteractionRequest request) {
        UUID membershipId = membershipRepository
            .findByWorkspaceIdAndUserId(workspaceId, claims.userId())
            .orElseThrow()
            .getId();
        return ApiResponse.ok(aiInteractionService.askAi(workspaceId, membershipId, request));
    }

    @GetMapping("/api/memberships/{membershipId}/ai/history")
    public ApiResponse<PageResponse<AiInteractionResponse>> getHistory(
            @PathVariable UUID membershipId,
            @RequestParam(required = false, defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(aiInteractionService.getHistory(membershipId, search, page, size));
    }

    @GetMapping("/api/ai/interactions/{id}")
    public ApiResponse<AiInteractionResponse> getById(@PathVariable UUID id) {
        return ApiResponse.ok(aiInteractionService.getById(id));
    }

    @PatchMapping("/api/ai/interactions/{id}/action")
    public ApiResponse<AiInteractionResponse> updateUserAction(
            @PathVariable UUID id,
            @RequestBody Map<String, String> body) {
        return ApiResponse.ok(aiInteractionService.updateUserAction(id, body.get("action")));
    }
}
