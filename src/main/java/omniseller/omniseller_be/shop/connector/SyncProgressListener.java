package omniseller.omniseller_be.shop.connector;

@FunctionalInterface
public interface SyncProgressListener {

    void onProgress(int total, int processed, int failed);
}
