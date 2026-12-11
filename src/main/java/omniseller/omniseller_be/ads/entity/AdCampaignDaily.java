package omniseller.omniseller_be.ads.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "ad_campaign_daily")
@Getter
@Setter
@NoArgsConstructor
public class AdCampaignDaily {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private AdCampaign campaign;

    @Column(name = "stat_date", nullable = false)
    private LocalDate statDate;

    @Column(name = "spend", nullable = false)
    private Long spend;

    @Column(name = "gmv", nullable = false)
    private Long gmv;

    @Column(name = "orders", nullable = false)
    private Integer orders;

    @Column(name = "impressions")
    private Long impressions;

    @Column(name = "clicks")
    private Long clicks;

    @Column(name = "source", length = 5, nullable = false)
    private String source;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
