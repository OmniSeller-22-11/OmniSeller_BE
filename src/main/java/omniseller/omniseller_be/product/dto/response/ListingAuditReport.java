package omniseller.omniseller_be.product.dto.response;

import java.util.List;

public record ListingAuditReport(
    List<ListingAuditRow> rows,
    Integer averageScore,
    int needsFixCount,
    int bannedCount,
    long unlistedCount,
    boolean truncated,
    String rulesVersion,
    int passScore
) {
}
