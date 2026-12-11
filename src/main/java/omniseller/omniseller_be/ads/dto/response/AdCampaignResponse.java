package omniseller.omniseller_be.ads.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record AdCampaignResponse(
    UUID id,
    UUID productId,
    String productName,
    UUID shopId,
    String shopName,
    String name,
    String channelAdType,
    String objective,
    Long dailyBudget,
    LocalDate startDate,
    LocalDate endDate,
    Long totalRevenue,
    BigDecimal roasActual,
    BigDecimal roasBreakeven,
    String healthStatus,
    Instant createdAt,
    BigDecimal targetRoas,
    AdWindowStats shortWindow,
    AdWindowStats longWindow,
    LocalDate lastStatDate
) {
}
