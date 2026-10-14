package omniseller.omniseller_be.product.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.product.enums.ChannelItemStatus;
import omniseller.omniseller_be.shop.entity.Shop;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "product_listing", uniqueConstraints = {
        @UniqueConstraint(name = "uq_product_listing", columnNames = {"product_id", "shop_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductListing {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @Column(name = "external_item_id", length = 50)
    private String externalItemId;

    @Column(name = "external_sku", length = 50)
    private String externalSku;

    @Column(name = "channel_price")
    private Long channelPrice;

    @Column(name = "channel_stock")
    private Integer channelStock;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel_status", length = 10)
    private ChannelItemStatus channelStatus;

    @Column(name = "is_synced", nullable = false)
    private boolean isSynced;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;
}
