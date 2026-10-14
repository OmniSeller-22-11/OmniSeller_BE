package omniseller.omniseller_be.ai.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.ai.enums.AiVerdict;
import omniseller.omniseller_be.ai.enums.RiskLevel;
import omniseller.omniseller_be.ai.enums.UserAction;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.workspace.entity.Membership;

import java.time.Instant;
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

    @Enumerated(EnumType.STRING)
    @Column(name = "verdict", length = 20)
    private AiVerdict verdict;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", length = 8)
    private RiskLevel riskLevel;

    @Column(name = "ai_reason", columnDefinition = "text")
    private String aiReason;

    @Column(name = "ai_suggestion", columnDefinition = "text")
    private String aiSuggestion;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_action", length = 12)
    private UserAction userAction;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
