package omniseller.omniseller_be.order.entity;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class OrderHeaderId implements Serializable {

    private UUID id;
    private Instant orderedAt;

    public OrderHeaderId() {}

    public OrderHeaderId(UUID id, Instant orderedAt) {
        this.id = id;
        this.orderedAt = orderedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OrderHeaderId that = (OrderHeaderId) o;
        return Objects.equals(id, that.id) && Objects.equals(orderedAt, that.orderedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, orderedAt);
    }
}
