package omniseller.omniseller_be.product.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "fee_schedule")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FeeSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 15)
    private Channel channel;

    @Column(name = "fee_type", nullable = false, length = 12)
    private FeeType feeType;

    @Column(name = "category_code", length = 100)
    private String categoryCode;

    @Column(name = "shop_type", length = 8)
    private ShopType shopType;

    @Column(name = "rate_pct", nullable = false, precision = 6, scale = 3)
    private BigDecimal ratePct;

    @Column(name = "fixed_amount", nullable = false)
    private Long fixedAmount;

    @Column(name = "cap_amount")
    private Long capAmount;

    @Column(name = "fee_base", nullable = false, length = 24)
    private FeeBase feeBase;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "source_url", columnDefinition = "TEXT")
    private String sourceUrl;

    @Column(length = 255)
    private String note;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;
}
