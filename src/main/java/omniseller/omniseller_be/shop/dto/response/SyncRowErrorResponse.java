package omniseller.omniseller_be.shop.dto.response;

public record SyncRowErrorResponse(
    Integer row,
    String message
) {
}
