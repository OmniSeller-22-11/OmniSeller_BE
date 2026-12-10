package omniseller.omniseller_be.ai.controller;

import omniseller.omniseller_be.ai.dto.response.AiReminderResponse;
import omniseller.omniseller_be.ai.service.AiReminderService;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.security.RequiresFeature;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiresFeature("ai")
public class AiReminderController {

    private final AiReminderService aiReminderService;

    public AiReminderController(AiReminderService aiReminderService) {
        this.aiReminderService = aiReminderService;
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

    @PatchMapping("/api/ai/reminders/{id}/resolve")
    public ApiResponse<Void> resolveReminder(@PathVariable UUID id) {
        aiReminderService.resolveReminder(id);
        return ApiResponse.ok(null);
    }
}
