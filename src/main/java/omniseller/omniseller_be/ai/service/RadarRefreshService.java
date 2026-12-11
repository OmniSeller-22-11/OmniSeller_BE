package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.common.event.WorkspaceDataChangedEvent;

import java.util.UUID;

public interface RadarRefreshService {

    void prepareLater(UUID workspaceId);

    void onDataChanged(WorkspaceDataChangedEvent event);
}
