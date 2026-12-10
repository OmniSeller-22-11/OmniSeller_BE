package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.radar.RadarPreview;

import java.util.Set;
import java.util.UUID;

public interface RadarService {

    int scan(UUID workspaceId);

    RadarPreview preview(UUID workspaceId, Set<ReminderType> types);
}
