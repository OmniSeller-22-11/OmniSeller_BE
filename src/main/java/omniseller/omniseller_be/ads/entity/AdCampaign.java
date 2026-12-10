package omniseller.omniseller_be.ads.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.ads.enums.AdObjective;
import omniseller.omniseller_be.ads.enums.CampaignHealth;
import omniseller.omniseller_be.ads.enums.ChannelAdType;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.workspace.entity.Workspace;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "ad_campaign")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdCampaign {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @Column(name = "name", length = 200, nullable = false)
    private String name;

    @Column(name = "channel_ad_type", length = 15, nullable = false)
    private ChannelAdType channelAdType;

    @Column(name = "objective", length = 15, nullable = false)
    private AdObjective objective;

    @Column(name = "daily_budget", nullable = false)
    private Long dailyBudget;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "total_revenue")
    private Long totalRevenue;

    @Column(name = "roas_actual", precision = 6, scale = 2)
    private BigDecimal roasActual;

    @Column(name = "roas_breakeven", precision = 6, scale = 2)
    private BigDecimal roasBreakeven;

    @Column(name = "health_status", length = 20)
    private CampaignHealth healthStatus;

    @Column(name = "external_campaign_id", length = 100)
    private String externalCampaignId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
