package omniseller.omniseller_be.ai.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.request.AiUserActionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.service.AiInteractionService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.dto.PageResponse;
import omniseller.omniseller_be.common.security.CurrentUser;
import omniseller.omniseller_be.common.security.JwtClaims;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import omniseller.omniseller_be.common.security.RequiresFeature;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequiresFeature("ai")
public class AiInteractionController {

    private final AiInteractionService aiInteractionService;
    private final MembershipRepository membershipRepository;
    private final AiStreamErrorMapper streamErrorMapper;
    private final ObjectMapper objectMapper;

    public AiInteractionController(AiInteractionService aiInteractionService,
                                    MembershipRepository membershipRepository,
                                    AiStreamErrorMapper streamErrorMapper,
                                    ObjectMapper objectMapper) {
        this.aiInteractionService = aiInteractionService;
        this.membershipRepository = membershipRepository;
        this.streamErrorMapper = streamErrorMapper;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/api/workspaces/{workspaceId}/ai/ask")
    public ApiResponse<AiInteractionResponse> askAi(
            @PathVariable UUID workspaceId,
            @CurrentUser JwtClaims claims,
            @Valid @RequestBody AiInteractionRequest request) {
        return ApiResponse.ok(aiInteractionService.askAi(workspaceId, membershipId(workspaceId, claims), request));
    }

    @PostMapping("/api/workspaces/{workspaceId}/ai/ask/stream")
    public void askAiStream(
            @PathVariable UUID workspaceId,
            @CurrentUser JwtClaims claims,
            @Valid @RequestBody AiInteractionRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) throws IOException {
        UUID membershipId = membershipId(workspaceId, claims);
        AiSseWriter writer = new AiSseWriter(httpResponse, objectMapper);
        writer.open();
        try {
            AiInteractionResponse response = aiInteractionService.askAi(workspaceId, membershipId, request,
                writer::headline);
            writer.event("answer", ApiResponse.ok(response));
        } catch (RuntimeException e) {
            writer.event("error", streamErrorMapper.toResponse(e, httpRequest.getRequestURI()));
        }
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
            @Valid @RequestBody AiUserActionRequest request) {
        return ApiResponse.ok(aiInteractionService.updateUserAction(id, request));
    }

    private UUID membershipId(UUID workspaceId, JwtClaims claims) {
        return membershipRepository
            .findByWorkspaceIdAndUserId(workspaceId, claims.userId())
            .orElseThrow()
            .getId();
    }
}
