package omniseller.omniseller_be.billing.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.billing.enums.BillingCycle;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;
import omniseller.omniseller_be.workspace.entity.Workspace;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "subscription", uniqueConstraints = {
        @UniqueConstraint(name = "uq_subscription_ws", columnNames = {"workspace_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", nullable = false)
    private Plan plan;

    @Column(name = "billing_cycle", nullable = false, length = 10)
    private BillingCycle billingCycle;

    @Column(name = "current_period_start", nullable = false)
    private LocalDate currentPeriodStart;

    @Column(name = "current_period_end", nullable = false)
    private LocalDate currentPeriodEnd;

    @Column(nullable = false, length = 15)
    private SubscriptionStatus status;

    @Column(name = "ai_used_count", nullable = false)
    private Integer aiUsedCount;

    @Column(name = "ai_quota_reset_date", nullable = false)
    private LocalDate aiQuotaResetDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pending_plan_id")
    private Plan pendingPlan;

    @Column(name = "pending_billing_cycle", length = 10)
    private BillingCycle pendingBillingCycle;

    @Column(name = "grace_until")
    private LocalDate graceUntil;
}
