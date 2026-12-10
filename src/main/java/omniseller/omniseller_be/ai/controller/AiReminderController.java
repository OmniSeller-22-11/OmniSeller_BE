package omniseller.omniseller_be.ai.controller;

import omniseller.omniseller_be.ai.dto.response.AiReminderResponse;
import omniseller.omniseller_be.ai.service.AiReminderService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.RequiresFeature;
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

    public AiReminderController(AiReminderService aiReminderService, HealthReportService healthReportService) {
        this.aiReminderService = aiReminderService;
        this.healthReportService = healthReportService;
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
        return ApiResponse.ok(aiReminderService.getActiveReminders(workspaceId));
    }

    @PatchMapping("/api/ai/reminders/{id}/snooze")
    public ApiResponse<AiReminderResponse> snoozeReminder(@PathVariable UUID id,
                                                         @Valid @RequestBody SnoozeReminderRequest request) {
        return ApiResponse.ok(aiReminderService.snoozeReminder(id, request.days()));
    }

    @PatchMapping("/api/ai/reminders/{id}/resolve")
    public ApiResponse<Void> resolveReminder(@PathVariable UUID id) {
        aiReminderService.resolveReminder(id);
        return ApiResponse.ok(null);
    }
}
