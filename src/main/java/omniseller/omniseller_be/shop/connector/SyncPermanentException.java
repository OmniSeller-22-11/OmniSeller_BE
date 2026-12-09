package omniseller.omniseller_be.shop.connector;

import omniseller.omniseller_be.shop.importer.SyncRowError;

import java.util.List;

public class SyncPermanentException extends RuntimeException {

    private final transient List<SyncRowError> errors;
    private final int failedItems;

    public SyncPermanentException(String message, List<SyncRowError> errors, int failedItems) {
        super(message);
        this.errors = List.copyOf(errors);
        this.failedItems = failedItems;
    }

    public List<SyncRowError> errors() {
        return errors;
    }

    public int failedItems() {
        return failedItems;
    }
}
