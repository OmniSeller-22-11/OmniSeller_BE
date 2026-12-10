package omniseller.omniseller_be.billing.dto.response;

import java.time.Instant;

public record PaymentOrderResponse(
    long orderCode,
    String status,
    String planCode,
    String planName,
    String billingCycle,
    long amount,
    long credit,
    Instant createdAt,
    Instant paidAt
) {
}
