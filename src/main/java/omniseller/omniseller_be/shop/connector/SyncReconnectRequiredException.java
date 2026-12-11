package omniseller.omniseller_be.shop.connector;

public class SyncReconnectRequiredException extends RuntimeException {

    public SyncReconnectRequiredException(String message) {
        super(message);
    }
}
