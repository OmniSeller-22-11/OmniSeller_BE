package omniseller.omniseller_be.order.dto.response;

import java.time.LocalDate;

public record DailyBreakdownResponse(
    LocalDate date,
    Long gmv,
    Long orders,
    Long netProfit
) {
}
