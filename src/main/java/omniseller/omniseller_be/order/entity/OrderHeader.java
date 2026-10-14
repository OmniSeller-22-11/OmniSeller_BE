package omniseller.omniseller_be.order.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.order.enums.OrderStatus;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_header")
@IdClass(OrderHeaderId.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderHeader {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "shop_id", nullable = false)
    private UUID shopId;

    @Column(name = "external_order_id", length = 50, nullable = false)
    private String externalOrderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 12, nullable = false)
    private OrderStatus status;

    @Column(name = "item_count", nullable = false)
    private Short itemCount;

    @Column(name = "total_amount", nullable = false)
    private Long totalAmount;

    @Id
    @Column(name = "ordered_at", nullable = false)
    private Instant orderedAt;

    @Column(name = "synced_at", nullable = false)
    private Instant syncedAt;
}
