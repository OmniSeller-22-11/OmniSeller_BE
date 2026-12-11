package omniseller.omniseller_be.promotion.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.promotion.enums.DiscountMode;
import omniseller.omniseller_be.promotion.enums.PromoType;
import omniseller.omniseller_be.promotion.enums.PromotionStatus;
import omniseller.omniseller_be.workspace.entity.Workspace;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "promotion")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Promotion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(name = "promo_type", length = 12, nullable = false)
    private PromoType promoType;

    @Column(name = "discount_mode", length = 10, nullable = false)
    private DiscountMode discountMode;

    @Column(name = "discount_value", precision = 10, scale = 2, nullable = false)
    private BigDecimal discountValue;

    @Column(name = "max_discount")
    private Long maxDiscount;

    @Column(name = "min_order_value")
    private Long minOrderValue;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "applied_shop_ids", columnDefinition = "jsonb", nullable = false)
    private List<String> appliedShopIds;

    @Column(name = "usage_limit")
    private Integer usageLimit;

    @Column(name = "platform_voucher_cost", nullable = false)
    private Long platformVoucherCost;

    @Column(name = "status", length = 10, nullable = false)
    private PromotionStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
