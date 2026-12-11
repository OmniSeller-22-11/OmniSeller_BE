package omniseller.omniseller_be.shop.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ConnectionStatus;
import omniseller.omniseller_be.shop.enums.ShopType;
import omniseller.omniseller_be.workspace.entity.Workspace;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "shop")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Shop {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(nullable = false, length = 15)
    private Channel channel;

    @Column(name = "shop_name", nullable = false, length = 100)
    private String shopName;

    @Column(name = "external_shop_id", length = 50)
    private String externalShopId;

    @Column(name = "connection_status", nullable = false, length = 20)
    private ConnectionStatus connectionStatus;

    @Column(name = "access_token_enc", columnDefinition = "TEXT")
    private String accessTokenEnc;

    @Column(name = "refresh_token_enc", columnDefinition = "TEXT")
    private String refreshTokenEnc;

    @Column(name = "token_expires_at")
    private Instant tokenExpiresAt;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    @Column(name = "sync_alerted_at")
    private Instant syncAlertedAt;

    @Column(name = "product_count", nullable = false)
    private Integer productCount;

    @Column(name = "shop_type", nullable = false, length = 8)
    private ShopType shopType = ShopType.NORMAL;

    @Column(name = "business_entity", nullable = false, length = 12)
    private BusinessEntity businessEntity = BusinessEntity.HOUSEHOLD;
}
