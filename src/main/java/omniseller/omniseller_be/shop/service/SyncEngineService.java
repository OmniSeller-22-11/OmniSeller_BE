package omniseller.omniseller_be.shop.service;

public interface SyncEngineService {

    int runDueJobs();

    int recoverStaleJobs();
}
