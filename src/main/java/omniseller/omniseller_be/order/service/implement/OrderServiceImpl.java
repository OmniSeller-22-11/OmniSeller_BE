package omniseller.omniseller_be.order.service.implement;

import omniseller.omniseller_be.order.dto.response.OrderHeaderResponse;
import omniseller.omniseller_be.order.dto.response.DailyBreakdownResponse;
import omniseller.omniseller_be.order.dto.response.ReportSummaryResponse;
import omniseller.omniseller_be.order.entity.OrderHeader;
import omniseller.omniseller_be.order.repository.OrderHeaderRepository;
import omniseller.omniseller_be.order.service.OrderService;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.shop.repository.ShopRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private final OrderHeaderRepository orderHeaderRepository;
    private final ShopRepository shopRepository;
    private final FeatureGateService featureGateService;

    public OrderServiceImpl(OrderHeaderRepository orderHeaderRepository,
                            ShopRepository shopRepository,
                            FeatureGateService featureGateService) {
        this.orderHeaderRepository = orderHeaderRepository;
        this.shopRepository = shopRepository;
        this.featureGateService = featureGateService;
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
