package omniseller.omniseller_be.shop.importer;

import java.util.ArrayList;
import java.util.List;

public class ImportErrors {

    private final int maxStored;
    private final List<SyncRowError> stored = new ArrayList<>();
    private int count;

    public ImportErrors(int maxStored) {
        this.maxStored = maxStored;
    }

    public void add(int row, String message) {
        count++;
        if (stored.size() < maxStored) {
            stored.add(new SyncRowError(row, message));
        }
    }

    public List<SyncRowError> stored() {
        return List.copyOf(stored);
    }

    public int count() {
        return count;
    }
}
