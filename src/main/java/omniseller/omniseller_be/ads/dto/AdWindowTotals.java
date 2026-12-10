package omniseller.omniseller_be.ads.dto;

import java.time.LocalDate;

public record AdWindowTotals(
    Long spend,
    Long gmv,
    Long orders,
    Long days,
    LocalDate firstDate,
    LocalDate lastDate
) {
}
