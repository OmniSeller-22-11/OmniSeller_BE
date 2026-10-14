package omniseller.omniseller_be.billing.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

@Entity
@Table(name = "plan")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Short id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(name = "price_monthly", nullable = false)
    private Integer priceMonthly;

    @Column(name = "max_shops", nullable = false)
    private Short maxShops;

    @Column(name = "max_staff", nullable = false)
    private Short maxStaff;

    @Column(name = "ai_quota_monthly", nullable = false)
    private Integer aiQuotaMonthly;

    @Column(name = "sync_interval_min", nullable = false)
    private Short syncIntervalMin;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "feature_flags", nullable = false, columnDefinition = "jsonb")
    private List<String> featureFlags;
}
