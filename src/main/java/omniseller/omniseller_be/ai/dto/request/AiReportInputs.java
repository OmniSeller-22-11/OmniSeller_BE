package omniseller.omniseller_be.ai.dto.request;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record AiReportInputs(
    @Positive Integer days,
    @Size(max = 20) String metric,
    LocalDate date
) {
}
