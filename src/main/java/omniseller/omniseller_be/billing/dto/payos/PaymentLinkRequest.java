package omniseller.omniseller_be.billing.dto.payos;

import java.time.Instant;

public record PaymentLinkRequest(
    long orderCode,
    long amount,
    String description,
    String itemName,
    String returnUrl,
    String cancelUrl,
    Instant expiresAt
) {
}
