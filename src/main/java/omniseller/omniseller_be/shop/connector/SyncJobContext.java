package omniseller.omniseller_be.shop.connector;

public record SyncJobContext(
    SyncJobDescriptor job,
    SyncProgressListener progress
) {
}
