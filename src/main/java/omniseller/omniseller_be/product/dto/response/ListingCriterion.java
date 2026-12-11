package omniseller.omniseller_be.product.dto.response;

import java.util.List;

public record ListingCriterion(
    String code,
    String label,
    int score,
    int weight,
    String status,
    List<ListingIssue> issues
) {
}
