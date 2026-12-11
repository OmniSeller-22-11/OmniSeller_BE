package omniseller.omniseller_be.billing.dto.response;

import java.time.LocalDate;

public record AiUsageResponse(
    int used,
    int quota,
    LocalDate resetDate
) {
}
