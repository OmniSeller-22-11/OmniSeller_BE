package omniseller.omniseller_be.ads.dto.response;

import java.math.BigDecimal;

public record AdWindowStats(
    int windowDays,
    int daysWithData,
    long spend,
    long gmv,
    long orders,
    BigDecimal roas
) {
}
