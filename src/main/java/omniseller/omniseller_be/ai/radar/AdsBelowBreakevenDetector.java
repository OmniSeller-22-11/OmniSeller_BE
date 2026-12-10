package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ads.dto.response.AdCampaignPerformanceResponse;
import omniseller.omniseller_be.ads.dto.response.AdCampaignResponse;
import omniseller.omniseller_be.ads.dto.response.AdDailyPoint;
import omniseller.omniseller_be.ads.service.AdCampaignService;
import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class AdsBelowBreakevenDetector implements RadarDetector {

    private static final int WEEK_DAYS = 7;
    private static final int MONEY_SCALE = 0;

    private final AdCampaignService adCampaignService;

    public AdsBelowBreakevenDetector(AdCampaignService adCampaignService) {
        this.adCampaignService = adCampaignService;
    }

    @Override
    public String feature() {
        return "ads";
    }

    @Override
    public ReminderType type() {
        return ReminderType.ADS_BELOW_BREAKEVEN;
    }

    @Override
    public List<RadarSignal> detect(RadarContext context) {
        RadarProperties properties = context.properties();
        List<RadarSignal> signals = new ArrayList<>();
        for (AdCampaignResponse campaign : adCampaignService.getByWorkspace(context.workspaceId())) {
            BigDecimal breakeven = campaign.roasBreakeven();
            if (breakeven == null || breakeven.signum() <= 0) {
                continue;
            }
            AdCampaignPerformanceResponse performance = adCampaignService.getPerformance(context.workspaceId(),
                campaign.id());
            List<AdDailyPoint> active = performance.daily().stream()
                .filter(point -> point.spend() > 0)
                .sorted(Comparator.comparing(AdDailyPoint::date))
                .toList();
            if (!belowForConsecutiveDays(active, breakeven, properties.adsConsecutiveDays(), context.today())) {
                continue;
            }
            LocalDate last = active.get(active.size() - 1).date();
            List<AdDailyPoint> window = active.stream()
                .filter(point -> point.date().isAfter(last.minusDays(properties.adsWindowDays())))
                .toList();
            long spend = window.stream().mapToLong(AdDailyPoint::spend).sum();
            long gmv = window.stream().mapToLong(AdDailyPoint::gmv).sum();
            long loss = window.stream().mapToLong(point -> dailyLoss(point, breakeven)).sum();
            long weekly = Math.round(loss * (double) WEEK_DAYS / window.size());
            if (weekly <= 0) {
                continue;
            }
            BigDecimal confidence = window.size() >= WEEK_DAYS ? properties.confidence().ads()
                : properties.confidence().adsShortData();
            if (performance.economics() != null && performance.economics().missingFeeTypes() != null
                && !performance.economics().missingFeeTypes().isEmpty()) {
                confidence = confidence.min(properties.confidence().missingFees());
            }
            long scaleDown = performance.stats() == null ? 0 : performance.stats().budgetScaleDown();
            String suggestion = scaleDown > 0
                ? "Giảm ngân sách xuống " + RadarFormat.vnd(scaleDown) + "/ngày hoặc tạm dừng đến khi ROAS đạt "
                    + RadarFormat.decimal(breakeven)
                : "Tạm dừng hoặc giảm ngân sách đến khi ROAS đạt " + RadarFormat.decimal(breakeven);
            signals.add(new RadarSignal(ReminderType.ADS_BELOW_BREAKEVEN, Severity.CRITICAL,
                "campaign:" + campaign.id(), campaign.shopId(), campaign.productId(),
                "Quảng cáo \"" + campaign.name() + "\" lỗ " + properties.adsConsecutiveDays() + " ngày liền",
                "ROAS " + RadarFormat.decimal(roas(gmv, spend)) + ", cần " + RadarFormat.decimal(breakeven)
                    + " để hoà vốn",
                suggestion, "Xử lý", "/ads?campaign=" + campaign.id(), weekly, confidence,
                window.size() + " ngày gần nhất chi " + RadarFormat.vnd(spend) + ", doanh thu " + RadarFormat.vnd(gmv)
                    + ". Hoà vốn cần doanh thu = chi × " + RadarFormat.decimal(breakeven) + ", phần thiếu quy ra lãi là "
                    + RadarFormat.vnd(loss) + " → " + RadarFormat.vnd(weekly) + "/tuần"));
        }
        return signals;
    }

    private static boolean belowForConsecutiveDays(List<AdDailyPoint> active, BigDecimal breakeven, int days,
                                                   LocalDate today) {
        if (active.size() < days) {
            return false;
        }
        List<AdDailyPoint> tail = active.subList(active.size() - days, active.size());
        if (tail.get(tail.size() - 1).date().isBefore(today.minusDays(days))) {
            return false;
        }
        for (int i = 0; i < tail.size(); i++) {
            AdDailyPoint point = tail.get(i);
            if (i > 0 && !point.date().equals(tail.get(i - 1).date().plusDays(1))) {
                return false;
            }
            if (roas(point.gmv(), point.spend()).compareTo(breakeven) >= 0) {
                return false;
            }
        }
        return true;
    }

    private static long dailyLoss(AdDailyPoint point, BigDecimal breakeven) {
        BigDecimal covered = BigDecimal.valueOf(point.gmv()).divide(breakeven, MONEY_SCALE, RoundingMode.HALF_UP);
        return Math.max(0, point.spend() - covered.longValue());
    }

    private static BigDecimal roas(long gmv, long spend) {
        return spend <= 0 ? BigDecimal.ZERO
            : BigDecimal.valueOf(gmv).divide(BigDecimal.valueOf(spend), 2, RoundingMode.HALF_UP);
    }
}
