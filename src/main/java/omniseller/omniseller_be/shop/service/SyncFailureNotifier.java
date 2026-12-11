package omniseller.omniseller_be.shop.service;

import omniseller.omniseller_be.common.event.SyncJobFailedEvent;

public interface SyncFailureNotifier {

    void onSyncFailed(SyncJobFailedEvent event);
}
