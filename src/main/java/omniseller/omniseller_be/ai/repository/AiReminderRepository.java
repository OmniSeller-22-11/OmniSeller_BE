package omniseller.omniseller_be.ai.repository;

import omniseller.omniseller_be.ai.entity.AiReminder;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.enums.ReminderType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AiReminderRepository extends JpaRepository<AiReminder, UUID> {

    List<AiReminder> findByWorkspaceIdAndStatusOrderBySeverityAscCreatedAtDesc(UUID workspaceId, ReminderStatus status);

    boolean existsByIdAndWorkspaceId(UUID id, UUID workspaceId);

    boolean existsByWorkspaceIdAndTargetProductIdAndReminderTypeAndStatus(
        UUID workspaceId, UUID targetProductId, ReminderType reminderType, ReminderStatus status);

    boolean existsByWorkspaceIdAndReminderTypeAndStatus(
        UUID workspaceId, ReminderType reminderType, ReminderStatus status);
}
