package omniseller.omniseller_be.order.service.implement;

import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.order.dto.response.ProductSales;
import omniseller.omniseller_be.order.dto.response.ProductSalesReport;
import omniseller.omniseller_be.order.dto.response.OrderHeaderResponse;
import omniseller.omniseller_be.order.dto.response.DailyBreakdownResponse;
import omniseller.omniseller_be.order.dto.response.ReportSummaryResponse;
import omniseller.omniseller_be.order.dto.response.ShopOrderStatsResponse;
import omniseller.omniseller_be.order.dto.response.ProductOrderLineResponse;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.order.config.ReportProperties;
import omniseller.omniseller_be.ads.dto.response.AdCampaignResponse;
import omniseller.omniseller_be.ads.service.AdCampaignService;
import omniseller.omniseller_be.common.exception.FeatureLockedException;
import omniseller.omniseller_be.common.exception.FeatureNotAvailableException;
import omniseller.omniseller_be.order.dto.LineCost;
import omniseller.omniseller_be.order.dto.LineProfits;
import omniseller.omniseller_be.order.dto.ReportRawData;
import omniseller.omniseller_be.order.service.LineProfitService;
import omniseller.omniseller_be.order.dto.response.ReportBreakdownResponse;
import omniseller.omniseller_be.order.service.ReportBreakdownCalculator;
import omniseller.omniseller_be.order.entity.OrderHeader;
import omniseller.omniseller_be.order.repository.OrderHeaderRepository;
import omniseller.omniseller_be.order.repository.OrderLineRepository;
import omniseller.omniseller_be.order.service.OrderService;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.shop.entity.Shop;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private static final long SECONDS_PER_DAY = 86_400L;
    private static final String REPORT_FEATURE = "report";
    private static final String INVALID_DAYS = "Số ngày báo cáo phải từ 1 đến %d";

    private final OrderHeaderRepository orderHeaderRepository;
    private final OrderLineRepository orderLineRepository;
    private final ShopRepository shopRepository;
    private final FeatureGateService featureGateService;
    private final ReportBreakdownCalculator reportBreakdownCalculator;
    private final ReportProperties reportProperties;
    private final LineProfitService lineProfitService;
    private final AdCampaignService adCampaignService;
    private final PermissionEvaluator permissionEvaluator;

    @Autowired
    public OrderServiceImpl(OrderHeaderRepository orderHeaderRepository,
                            OrderLineRepository orderLineRepository,
                            ShopRepository shopRepository,
                            FeatureGateService featureGateService,
                            ReportBreakdownCalculator reportBreakdownCalculator,
                            ReportProperties reportProperties,
                            LineProfitService lineProfitService,
                            AdCampaignService adCampaignService,
                            PermissionEvaluator permissionEvaluator) {
        this.permissionEvaluator = permissionEvaluator;
        this.orderHeaderRepository = orderHeaderRepository;
        this.orderLineRepository = orderLineRepository;
        this.shopRepository = shopRepository;
        this.featureGateService = featureGateService;
        this.reportBreakdownCalculator = reportBreakdownCalculator;
        this.reportProperties = reportProperties;
        this.lineProfitService = lineProfitService;
        this.adCampaignService = adCampaignService;
    }

    @Override
    public ReportBreakdownResponse getReportBreakdown(UUID workspaceId, Integer days, UUID shopId) {
        featureGateService.requireFeature(workspaceId, REPORT_FEATURE);
        return breakdown(workspaceId, days == null ? reportProperties.defaultDays() : days, shopId);
    }

    private ReportBreakdownResponse breakdown(UUID workspaceId, int period, UUID shopId) {
        if (period < 1 || period > reportProperties.maxDays()) {
            throw new BadRequestException(INVALID_DAYS.formatted(reportProperties.maxDays()));
        }
        permissionEvaluator.requireShop(shopId);
        List<Shop> shops = shopId == null
            ? permissionEvaluator.visible(shopRepository.findByWorkspaceId(workspaceId), Shop::getId)
            : List.of(shopRepository.findByIdAndWorkspaceId(shopId, workspaceId)
                .orElseThrow(() -> new NotFoundException("Shop not found")));
        ZoneId zone = ZoneId.of(reportProperties.zone());
        LocalDate to = LocalDate.now(zone);
        LocalDate from = to.minusDays(period - 1L);
        LocalDate previousFrom = from.minusDays(period);
        List<ReportRawData.ShopInfo> shopInfos = shops.stream()
            .map(shop -> new ReportRawData.ShopInfo(shop.getId(), shop.getChannel().toJson(), shop.getShopName()))
            .toList();
        if (shops.isEmpty()) {
            return reportBreakdownCalculator.calculate(new ReportRawData(from, to, period, shopId, shopInfos, List.of(),
                List.of(), List.of()));
        }
        UUID[] shopIds = shops.stream().map(Shop::getId).toArray(UUID[]::new);
        Instant start = previousFrom.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();
        List<ReportRawData.DailyShopRow> daily = orderHeaderRepository
            .aggregateDailyByShop(shopIds, start, end, reportProperties.zone()).stream()
            .map(row -> new ReportRawData.DailyShopRow(toLocalDate(row[0]), (UUID) row[1], number(row[2]),
                number(row[3]), number(row[4]), number(row[5])))
            .toList();
        List<LineCost> lines = orderLineRepository.aggregateDailyLines(shopIds, start, end, reportProperties.zone())
            .stream()
            .map(row -> new LineCost(toLocalDate(row[0]), (UUID) row[1], (UUID) row[2], (String) row[3],
                (String) row[4], nullableNumber(row[5]), nullableNumber(row[6]), number(row[7]), number(row[8]),
                number(row[9])))
            .toList();
        LineProfits profits = lineProfitService.profits(workspaceId, lines);
        return reportBreakdownCalculator.calculate(new ReportRawData(from, to, period, shopId, shopInfos, daily,
            profits.lines(), profits.missingFeeTypes()));
    }

    @Override
    public ProductSalesReport getProductSales(UUID workspaceId, int days) {
        if (days < 1 || days > reportProperties.maxDays()) {
            throw new BadRequestException(INVALID_DAYS.formatted(reportProperties.maxDays()));
        }
        ZoneId zone = ZoneId.of(reportProperties.zone());
        LocalDate to = LocalDate.now(zone);
        LocalDate from = to.minusDays(days - 1L);
        List<Shop> shops = permissionEvaluator.visible(shopRepository.findByWorkspaceId(workspaceId), Shop::getId);
        if (shops.isEmpty()) {
            return new ProductSalesReport(from, to, days, List.of(), List.of());
        }
        UUID[] shopIds = shops.stream().map(Shop::getId).toArray(UUID[]::new);
        List<LineCost> lines = orderLineRepository.aggregateDailyLines(shopIds, from.atStartOfDay(zone).toInstant(),
                to.plusDays(1).atStartOfDay(zone).toInstant(), reportProperties.zone())
            .stream()
            .map(row -> new LineCost(toLocalDate(row[0]), (UUID) row[1], (UUID) row[2], (String) row[3],
                (String) row[4], nullableNumber(row[5]), nullableNumber(row[6]), number(row[7]), number(row[8]),
                number(row[9])))
            .filter(line -> line.productId() != null)
            .toList();
        LineProfits profits = lineProfitService.profits(workspaceId, lines);
        Map<List<UUID>, ProductSales> totals = new LinkedHashMap<>();
        for (ReportRawData.LineRow line : profits.lines()) {
            totals.merge(List.of(line.shopId(), line.productId()),
                new ProductSales(line.shopId(), line.productId(), line.sku(), line.name(), line.units(),
                    line.revenue(), line.profit()),
                (left, right) -> new ProductSales(left.shopId(), left.productId(), left.sku(), left.name(),
                    left.units() + right.units(), left.revenue() + right.revenue(),
                    left.profit() == null || right.profit() == null ? null : left.profit() + right.profit()));
        }
        return new ProductSalesReport(from, to, days, List.copyOf(totals.values()), profits.missingFeeTypes());
    }

    private static Long nullableNumber(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private static LocalDate toLocalDate(Object value) {
        return value instanceof LocalDate date ? date : ((java.sql.Date) value).toLocalDate();
    }

    @Override
    public Page<OrderHeaderResponse> getOrders(UUID workspaceId, Pageable pageable) {
        featureGateService.requireFeature(workspaceId, "report");
        List<UUID> shopIds = permissionEvaluator.visible(shopRepository.findByWorkspaceId(workspaceId), Shop::getId).stream()
            .map(s -> s.getId())
            .toList();
        if (shopIds.isEmpty()) {
            return Page.empty(pageable);
        }
        return orderHeaderRepository.findByShopIdIn(shopIds, pageable)
            .map(this::toResponse);
    }

    @Override
    public ReportSummaryResponse getReportSummary(UUID workspaceId) {
        featureGateService.requireFeature(workspaceId, REPORT_FEATURE);
        ReportBreakdownResponse report = breakdown(workspaceId, reportProperties.summaryDays(), null);
        return new ReportSummaryResponse(report.days(), report.current().gmv(), report.current().orders(),
            report.current().profit(), report.current().profitCoveragePct(), averageRoas(workspaceId));
    }

    private BigDecimal averageRoas(UUID workspaceId) {
        List<AdCampaignResponse> campaigns;
        try {
            campaigns = adCampaignService.getByWorkspace(workspaceId);
        } catch (FeatureNotAvailableException | FeatureLockedException e) {
            return null;
        }
        long spend = 0;
        long gmv = 0;
        for (AdCampaignResponse campaign : campaigns) {
            if (campaign.longWindow() != null) {
                spend += campaign.longWindow().spend();
                gmv += campaign.longWindow().gmv();
            }
        }
        return spend == 0 ? null : BigDecimal.valueOf(gmv).divide(BigDecimal.valueOf(spend), 2, RoundingMode.HALF_UP);
    }

    @Override
    public List<ProductOrderLineResponse> getRecentLinesForProduct(UUID workspaceId, UUID productId, int limit) {
        UUID[] shopIds = shopRepository.findByWorkspaceId(workspaceId).stream().map(Shop::getId).toArray(UUID[]::new);
        if (shopIds.length == 0) {
            return List.of();
        }
        return orderLineRepository.findRecentLinesForProduct(productId, shopIds, limit).stream()
            .map(row -> new ProductOrderLineResponse(
                (String) row[0],
                toInstant(row[1]),
                (String) row[2],
                (UUID) row[3],
                ((Number) row[4]).intValue(),
                ((Number) row[5]).longValue()))
            .toList();
    }

    private static Instant toInstant(Object value) {
        if (value instanceof Instant instant) {
            return instant;
        }
        if (value instanceof java.time.OffsetDateTime offset) {
            return offset.toInstant();
        }
        return ((java.sql.Timestamp) value).toInstant();
    }

    @Override
    public ShopOrderStatsResponse getShopOrderStats(UUID workspaceId, UUID shopId, int days) {
        shopRepository.findByIdAndWorkspaceId(shopId, workspaceId)
            .orElseThrow(() -> new NotFoundException("Shop not found"));
        Instant now = Instant.now();
        List<Object[]> rows = orderHeaderRepository.aggregateShopStats(shopId, now.minus(Duration.ofDays(days)));
        if (rows.isEmpty()) {
            return new ShopOrderStatsResponse(days, 0, 0, 0, 0, 0);
        }
        Object[] row = rows.getFirst();
        int spanDays = 0;
        if (row[4] != null) {
            long seconds = now.getEpochSecond() - ((Number) row[4]).longValue();
            spanDays = (int) Math.min(days, Math.max(1, (seconds + SECONDS_PER_DAY - 1) / SECONDS_PER_DAY));
        }
        return new ShopOrderStatsResponse(days, number(row[0]), number(row[1]), number(row[2]), number(row[3]),
            spanDays);
    }

    private static long number(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    @Override
    public List<DailyBreakdownResponse> getDailyBreakdown(UUID workspaceId, int days) {
        featureGateService.requireFeature(workspaceId, REPORT_FEATURE);
        return breakdown(workspaceId, days, null).daily().stream()
            .filter(point -> point.current())
            .map(point -> new DailyBreakdownResponse(point.date(), point.gmv(), point.orders(), point.profit()))
            .toList();
    }

    private OrderHeaderResponse toResponse(OrderHeader o) {

        return new OrderHeaderResponse(
            o.getId(),
            o.getShopId(),
            o.getExternalOrderId(),
            o.getStatus().name().toLowerCase(),
            o.getItemCount(),
            o.getTotalAmount(),
            o.getOrderedAt(),
            o.getSyncedAt()
        );
    }
}
