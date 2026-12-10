package omniseller.omniseller_be.billing.service;

import omniseller.omniseller_be.workspace.entity.Workspace;

import java.time.LocalDate;

public interface SubscriptionLifecycleService {

    void startTrial(Workspace workspace);

    boolean confirmPayment(long orderCode, long amountPaid, String reference);

    int advance(LocalDate today);

    int expireStaleOrders();
}
