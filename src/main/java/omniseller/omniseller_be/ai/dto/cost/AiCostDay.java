package omniseller.omniseller_be.ai.dto.cost;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AiCostDay(
    LocalDate day,
    BigDecimal costUsd,
    long requests,
    long cached,
    long fallbacks,
    long tokens,
    long background
) {
}
