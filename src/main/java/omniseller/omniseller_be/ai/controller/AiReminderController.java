package omniseller.omniseller_be.ai.controller;

import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.ai.dto.response.AiReminderResponse;
import omniseller.omniseller_be.ai.service.AiReminderService;
import omniseller.omniseller_be.ai.service.RadarRefreshService;
import omniseller.omniseller_be.ai.service.ReminderAnswerService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.CurrentUser;
import omniseller.omniseller_be.common.security.JwtClaims;
import omniseller.omniseller_be.common.security.RequiresFeature;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PostMapping;
import omniseller.omniseller_be.ai.dto.request.SnoozeReminderRequest;
import omniseller.omniseller_be.ai.dto.response.HealthReportResponse;
import omniseller.omniseller_be.ai.service.HealthReportService;
import jakarta.validation.Valid;

@RestController
@RequiresFeature("ai")
public class AiReminderController {

    private final AiReminderService aiReminderService;
    private final HealthReportService healthReportService;
    private final ReminderAnswerService reminderAnswerService;
    private final RadarRefreshService radarRefreshService;
    private final MembershipRepository membershipRepository;

    public AiReminderController(AiReminderService aiReminderService,
                                HealthReportService healthReportService,
                                ReminderAnswerService reminderAnswerService,
                                RadarRefreshService radarRefreshService,
                                MembershipRepository membershipRepository) {
        this.aiReminderService = aiReminderService;
        this.healthReportService = healthReportService;
        this.reminderAnswerService = reminderAnswerService;
        this.radarRefreshService = radarRefreshService;
        this.membershipRepository = membershipRepository;
    }

    @GetMapping("/api/workspaces/{workspaceId}/ai/reminders")
    public ApiResponse<List<AiReminderResponse>> getActiveReminders(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(aiReminderService.getActiveReminders(workspaceId));
    }

    @PatchMapping("/api/ai/reminders/{id}/dismiss")
    public ApiResponse<Void> dismissReminder(@PathVariable UUID id) {
        aiReminderService.dismissReminder(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/api/workspaces/{workspaceId}/ai/health-report")
    public ApiResponse<HealthReportResponse> healthReport(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(healthReportService.build(workspaceId));
    }

    @PostMapping("/api/workspaces/{workspaceId}/ai/reminders/scan")
    public ApiResponse<List<AiReminderResponse>> scan(@PathVariable UUID workspaceId) {
        aiReminderService.scanAndCreateReminders(workspaceId);
        radarRefreshService.prepareLater(workspaceId);
        return ApiResponse.ok(aiReminderService.getActiveReminders(workspaceId));
    }

    @PatchMapping("/api/ai/reminders/{id}/snooze")
    public ApiResponse<AiReminderResponse> snoozeReminder(@PathVariable UUID id,
                                                         @Valid @RequestBody SnoozeReminderRequest request) {
        return ApiResponse.ok(aiReminderService.snoozeReminder(id, request.days()));
    }

    @PostMapping("/api/workspaces/{workspaceId}/ai/reminders/{id}/open")
    public ApiResponse<AiInteractionResponse> openReminder(@PathVariable UUID workspaceId,
                                                           @PathVariable UUID id,
                                                           @CurrentUser JwtClaims claims) {
        UUID membershipId = membershipRepository.findByWorkspaceIdAndUserId(workspaceId, claims.userId())
            .orElseThrow()
            .getId();
        return ApiResponse.ok(reminderAnswerService.open(workspaceId, membershipId, id).orElse(null));
    }

    @PatchMapping("/api/ai/reminders/{id}/resolve")
    public ApiResponse<Void> resolveReminder(@PathVariable UUID id) {
        aiReminderService.resolveReminder(id);
        return ApiResponse.ok(null);
    }
}
