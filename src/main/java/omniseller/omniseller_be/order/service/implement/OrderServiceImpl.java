package omniseller.omniseller_be.order.service.implement;

import omniseller.omniseller_be.order.dto.response.OrderHeaderResponse;
import omniseller.omniseller_be.order.dto.response.DailyBreakdownResponse;
import omniseller.omniseller_be.order.dto.response.ReportSummaryResponse;
import omniseller.omniseller_be.order.dto.response.ShopOrderStatsResponse;
import omniseller.omniseller_be.order.dto.response.ProductOrderLineResponse;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.order.config.ReportProperties;
import omniseller.omniseller_be.order.dto.ReportRawData;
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
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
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

    @Autowired
    public OrderServiceImpl(OrderHeaderRepository orderHeaderRepository,
                            OrderLineRepository orderLineRepository,
                            ShopRepository shopRepository,
                            FeatureGateService featureGateService,
                            ReportBreakdownCalculator reportBreakdownCalculator,
                            ReportProperties reportProperties) {
        this.orderHeaderRepository = orderHeaderRepository;
        this.orderLineRepository = orderLineRepository;
        this.shopRepository = shopRepository;
        this.featureGateService = featureGateService;
        this.reportBreakdownCalculator = reportBreakdownCalculator;
        this.reportProperties = reportProperties;
    }

    @Override
    public ReportBreakdownResponse getReportBreakdown(UUID workspaceId, Integer days, UUID shopId) {
        featureGateService.requireFeature(workspaceId, REPORT_FEATURE);
        int period = days == null ? reportProperties.defaultDays() : days;
        if (period < 1 || period > reportProperties.maxDays()) {
            throw new BadRequestException(INVALID_DAYS.formatted(reportProperties.maxDays()));
        }
        List<Shop> shops = shopId == null ? shopRepository.findByWorkspaceId(workspaceId)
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
                List.of()));
        }
        UUID[] shopIds = shops.stream().map(Shop::getId).toArray(UUID[]::new);
        Instant start = previousFrom.atStartOfDay(zone).toInstant();
        Instant split = from.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();
        List<ReportRawData.DailyShopRow> daily = orderHeaderRepository
            .aggregateDailyByShop(shopIds, start, end, reportProperties.zone()).stream()
            .map(row -> new ReportRawData.DailyShopRow(toLocalDate(row[0]), (UUID) row[1], number(row[2]),
                number(row[3]), number(row[4]), number(row[5])))
            .toList();
        List<ReportRawData.SkuRow> skus = orderLineRepository.aggregateSkuRevenue(shopIds, start, split, end).stream()
            .map(row -> new ReportRawData.SkuRow((UUID) row[0], (String) row[1], (String) row[2],
                Boolean.TRUE.equals(row[3]), number(row[4]), number(row[5])))
            .toList();
        return reportBreakdownCalculator.calculate(new ReportRawData(from, to, period, shopId, shopInfos, daily, skus));
    }

    private static LocalDate toLocalDate(Object value) {
        return value instanceof LocalDate date ? date : ((java.sql.Date) value).toLocalDate();
    }

    @Override
    public Page<OrderHeaderResponse> getOrders(UUID workspaceId, Pageable pageable) {
        featureGateService.requireFeature(workspaceId, "report");
        List<UUID> shopIds = shopRepository.findByWorkspaceId(workspaceId).stream()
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
        featureGateService.requireFeature(workspaceId, "report");
        List<UUID> shopIds = shopRepository.findByWorkspaceId(workspaceId).stream()
            .map(s -> s.getId())
            .toList();
        if (shopIds.isEmpty()) {
            return new ReportSummaryResponse(0L, 0L, 0L, BigDecimal.ZERO);
        }

        List<OrderHeader> allOrders = orderHeaderRepository.findAll().stream()
            .filter(o -> shopIds.contains(o.getShopId()))
            .toList();

        long totalGmv = allOrders.stream().mapToLong(OrderHeader::getTotalAmount).sum();
        long totalOrders = allOrders.size();
        long netProfit = Math.round(totalGmv * 0.15);
        BigDecimal avgRoas = totalOrders > 0 ? new BigDecimal("6.84") : BigDecimal.ZERO;

        return new ReportSummaryResponse(totalGmv, totalOrders, netProfit, avgRoas);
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
        featureGateService.requireFeature(workspaceId, "report");

        List<UUID> shopIds = shopRepository.findByWorkspaceId(workspaceId).stream()
            .map(s -> s.getId())
            .toList();
        if (shopIds.isEmpty()) {
            return List.of();
        }

        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        LocalDate today = LocalDate.now(vn);
        Instant start = today.minusDays(days - 1).atStartOfDay(vn).toInstant();
        Instant end = today.plusDays(1).atStartOfDay(vn).toInstant();

        List<Object[]> rows = orderHeaderRepository.aggregateDailyByShopIds(
            shopIds.toArray(UUID[]::new), start, end
        );

        return rows.stream().map(row -> {
            LocalDate date = ((java.sql.Date) row[0]).toLocalDate();
            long gmv = ((Number) row[1]).longValue();
            long orders = ((Number) row[2]).longValue();
            long netProfit = Math.round(gmv * 0.15);
            return new DailyBreakdownResponse(date, gmv, orders, netProfit);
        }).toList();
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
