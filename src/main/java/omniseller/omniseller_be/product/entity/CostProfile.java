package omniseller.omniseller_be.product.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.shop.entity.Shop;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cost_profile", uniqueConstraints = {
        @UniqueConstraint(name = "uq_cost_profile", columnNames = {"product_id", "shop_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CostProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @Column(name = "platform_fee_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal platformFeePct;

    @Column(name = "shipping_cost", nullable = false)
    private Long shippingCost;

    @Column(name = "ad_cost_per_order", nullable = false)
    private Long adCostPerOrder;

    @Column(name = "net_profit")
    private Long netProfit;

    @Column(name = "net_margin_pct", precision = 5, scale = 2)
    private BigDecimal netMarginPct;

    @Column(name = "breakeven_price")
    private Long breakevenPrice;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
