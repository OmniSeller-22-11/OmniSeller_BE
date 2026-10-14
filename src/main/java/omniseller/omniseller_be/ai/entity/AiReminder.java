package omniseller.omniseller_be.ai.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.workspace.entity.Workspace;

import java.time.Instant;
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

    @Enumerated(EnumType.STRING)
    @Column(name = "reminder_type", length = 25, nullable = false)
    private ReminderType reminderType;

    @Enumerated(EnumType.STRING)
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

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 12, nullable = false)
    private ReminderStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;
}
