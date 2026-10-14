package omniseller.omniseller_be.content.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.shop.enums.Channel;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.util.Map;

@Entity
@Table(name = "rule_pack")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RulePack {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Short id;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", length = 15, nullable = false)
    private Channel channel;

    @Column(name = "version_date", nullable = false)
    private LocalDate versionDate;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "rules", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> rules;
}
