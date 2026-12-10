package omniseller.omniseller_be.product.dto.response;

public record ListingIssue(
    String code,
    String severity,
    String message
) {
}
