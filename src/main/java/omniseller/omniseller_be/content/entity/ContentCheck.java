package omniseller.omniseller_be.content.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.content.enums.CheckResult;
import omniseller.omniseller_be.product.entity.ProductListing;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "content_check")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ContentCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_listing_id", nullable = false)
    private ProductListing productListing;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_pack_id", nullable = false)
    private RulePack rulePack;

    @Column(name = "score", nullable = false)
    private Short score;

    @Column(name = "max_score", nullable = false)
    private Short maxScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "banned_words_result", length = 8, nullable = false)
    private CheckResult bannedWordsResult;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "banned_words_detail", columnDefinition = "jsonb")
    private Map<String, Object> bannedWordsDetail;

    @Enumerated(EnumType.STRING)
    @Column(name = "title_length_result", length = 8, nullable = false)
    private CheckResult titleLengthResult;

    @Enumerated(EnumType.STRING)
    @Column(name = "seo_keywords_result", length = 8, nullable = false)
    private CheckResult seoKeywordsResult;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "seo_keywords_detail", columnDefinition = "jsonb")
    private Map<String, Object> seoKeywordsDetail;

    @Enumerated(EnumType.STRING)
    @Column(name = "listing_rules_result", length = 8, nullable = false)
    private CheckResult listingRulesResult;

    @Enumerated(EnumType.STRING)
    @Column(name = "formatting_result", length = 8, nullable = false)
    private CheckResult formattingResult;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;
}
