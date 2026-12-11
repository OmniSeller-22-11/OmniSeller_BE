package omniseller.omniseller_be.ai.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.ai.enums.AiConfidence;
import omniseller.omniseller_be.ai.enums.AiTemplate;
import omniseller.omniseller_be.ai.enums.AiVerdict;
import omniseller.omniseller_be.ai.enums.RiskLevel;
import omniseller.omniseller_be.ai.enums.UserAction;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.workspace.entity.Membership;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "ai_interaction")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AiInteraction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "membership_id", nullable = false)
    private Membership membership;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id")
    private Shop shop;

    @Column(name = "context_label", length = 200)
    private String contextLabel;

    @Column(name = "selected_text", columnDefinition = "text", nullable = false)
    private String selectedText;

    @Column(name = "user_question", columnDefinition = "text", nullable = false)
    private String userQuestion;

    @Column(name = "verdict", length = 20)
    private AiVerdict verdict;

    @Column(name = "risk_level", length = 8)
    private RiskLevel riskLevel;

    @Column(name = "ai_reason", columnDefinition = "text")
    private String aiReason;

    @Column(name = "ai_suggestion", columnDefinition = "text")
    private String aiSuggestion;

    @Column(name = "user_action", length = 12)
    private UserAction userAction;

    @Column(name = "template", length = 20, nullable = false)
    private AiTemplate template = AiTemplate.GENERAL_QA;

    @Column(name = "screen", length = 40)
    private String screen;

    @Column(name = "headline", length = 200)
    private String headline;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "answer", columnDefinition = "jsonb")
    private Map<String, Object> answer;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "context_snapshot", columnDefinition = "jsonb")
    private Map<String, Object> contextSnapshot;

    @Column(name = "confidence", length = 6)
    private AiConfidence confidence;

    @Column(name = "prompt_version", length = 40)
    private String promptVersion;

    @Column(name = "provider", length = 10)
    private String provider;

    @Column(name = "model", length = 60)
    private String model;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;

    @Column(name = "reasoning_tokens")
    private Integer reasoningTokens;

    @Column(name = "latency_ms")
    private Integer latencyMs;

    @Column(name = "cost_usd", precision = 12, scale = 6)
    private BigDecimal costUsd;

    @Column(name = "attempts", nullable = false)
    private Integer attempts = 0;

    @Column(name = "cached", nullable = false)
    private boolean cached;

    @Column(name = "fallback", nullable = false)
    private boolean fallback;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "validation_flags", columnDefinition = "jsonb", nullable = false)
    private List<String> validationFlags = new ArrayList<>();

    @Column(name = "dismiss_reason", length = 200)
    private String dismissReason;

    @Column(name = "action_at")
    private Instant actionAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
