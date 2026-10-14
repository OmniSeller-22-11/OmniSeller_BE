package omniseller.omniseller_be.ads.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record AdCampaignRequest(
    @NotNull UUID productId,
    @NotNull UUID shopId,
    @NotBlank @Size(max = 200) String name,
    @NotBlank String channelAdType,
    @NotBlank String objective,
    @NotNull @Positive Long dailyBudget,
    @NotNull LocalDate startDate,
    @NotNull LocalDate endDate
) {
}
