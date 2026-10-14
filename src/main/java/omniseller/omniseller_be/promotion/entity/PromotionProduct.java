package omniseller.omniseller_be.promotion.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.promotion.enums.ImpactLabel;

@Entity
@Table(name = "promotion_product")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PromotionProduct {

    @EmbeddedId
    private PromotionProductId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("promotionId")
    @JoinColumn(name = "promotion_id")
    private Promotion promotion;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("productId")
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "profit_before")
    private Long profitBefore;

    @Column(name = "profit_after")
    private Long profitAfter;

    @Enumerated(EnumType.STRING)
    @Column(name = "impact_label", length = 5)
    private ImpactLabel impactLabel;
}
