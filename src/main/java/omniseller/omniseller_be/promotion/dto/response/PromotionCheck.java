package omniseller.omniseller_be.promotion.dto.response;

public record PromotionCheck(
    String code,
    String severity,
    String message
) {
}
