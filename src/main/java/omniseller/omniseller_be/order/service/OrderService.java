package omniseller.omniseller_be.order.service;

import omniseller.omniseller_be.order.dto.response.ProductSalesReport;
import omniseller.omniseller_be.order.dto.response.OrderHeaderResponse;
import omniseller.omniseller_be.order.dto.response.DailyBreakdownResponse;
import omniseller.omniseller_be.order.dto.response.ReportSummaryResponse;
import omniseller.omniseller_be.order.dto.response.ProductOrderLineResponse;
import omniseller.omniseller_be.order.dto.response.ReportBreakdownResponse;
import omniseller.omniseller_be.order.dto.response.ShopOrderStatsResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface OrderService {

    Page<OrderHeaderResponse> getOrders(UUID workspaceId, Pageable pageable);

    ReportSummaryResponse getReportSummary(UUID workspaceId);

    List<DailyBreakdownResponse> getDailyBreakdown(UUID workspaceId, int days);

    ShopOrderStatsResponse getShopOrderStats(UUID workspaceId, UUID shopId, int days);

    List<ProductOrderLineResponse> getRecentLinesForProduct(UUID workspaceId, UUID productId, int limit);

    ReportBreakdownResponse getReportBreakdown(UUID workspaceId, Integer days, UUID shopId);

    ProductSalesReport getProductSales(UUID workspaceId, int days);
}
