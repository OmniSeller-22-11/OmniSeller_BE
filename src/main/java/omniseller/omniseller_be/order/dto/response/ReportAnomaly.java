package omniseller.omniseller_be.order.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ReportAnomaly(
    LocalDate date,
    String metric,
    String direction,
    long value,
    long baseline,
    BigDecimal deviationPct
) {
}
