package omniseller.omniseller_be.ai.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.radar.RadarEvidence;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.workspace.entity.Workspace;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "ai_reminder")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AiReminder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(name = "reminder_type", length = 25, nullable = false)
    private ReminderType reminderType;

    @Column(name = "severity", length = 10, nullable = false)
    private Severity severity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_product_id")
    private Product targetProduct;

    @Column(name = "title", length = 200, nullable = false)
    private String title;

    @Column(name = "subtitle", length = 300)
    private String subtitle;

    @Column(name = "action_label", length = 50)
    private String actionLabel;

    @Column(name = "status", length = 12, nullable = false)
    private ReminderStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "shop_id")
    private UUID shopId;

    @Column(name = "target_key", length = 80)
    private String targetKey;

    @Column(name = "impact_weekly")
    private Long impactWeekly;

    @Column(name = "confidence", precision = 4, scale = 2)
    private BigDecimal confidence;

    @Column(name = "score")
    private Long score;

    @Column(name = "impact_basis", length = 400)
    private String impactBasis;

    @Column(name = "suggestion", length = 300)
    private String suggestion;

    @Column(name = "action_path", length = 200)
    private String actionPath;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "signals", nullable = false, columnDefinition = "jsonb")
    private List<RadarEvidence> signals = new ArrayList<>();

    @Column(name = "snoozed_until")
    private Instant snoozedUntil;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "cleared_at")
    private Instant clearedAt;

    @Column(name = "prepared_until")
    private Instant preparedUntil;
}
