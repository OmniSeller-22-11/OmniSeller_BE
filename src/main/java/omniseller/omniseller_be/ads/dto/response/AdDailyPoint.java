package omniseller.omniseller_be.ads.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AdDailyPoint(
    LocalDate date,
    long spend,
    long gmv,
    int orders,
    BigDecimal roas
) {
}
