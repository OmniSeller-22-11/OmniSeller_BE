package omniseller.omniseller_be.order.controller;

import omniseller.omniseller_be.common.security.RequiresFeature;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.order.dto.response.OrderHeaderResponse;
import omniseller.omniseller_be.order.dto.response.DailyBreakdownResponse;
import omniseller.omniseller_be.order.dto.response.ReportBreakdownResponse;
import omniseller.omniseller_be.order.dto.response.ReportSummaryResponse;
import omniseller.omniseller_be.order.service.OrderService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiresFeature("report")
@RequestMapping("/api/workspaces/{workspaceId}/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ApiResponse<Page<OrderHeaderResponse>> getOrders(@PathVariable UUID workspaceId,
                                                             Pageable pageable) {
        return ApiResponse.ok(orderService.getOrders(workspaceId, pageable));
    }

    @GetMapping("/report-summary")
    public ApiResponse<ReportSummaryResponse> getReportSummary(@PathVariable UUID workspaceId) {
        return ApiResponse.ok(orderService.getReportSummary(workspaceId));
    }

    @GetMapping("/report-breakdown")
    public ApiResponse<ReportBreakdownResponse> getReportBreakdown(@PathVariable UUID workspaceId,
                                                                   @RequestParam(required = false) Integer days,
                                                                   @RequestParam(required = false) UUID shopId) {
        return ApiResponse.ok(orderService.getReportBreakdown(workspaceId, days, shopId));
    }

    @GetMapping("/daily-breakdown")
    public ApiResponse<List<DailyBreakdownResponse>> getDailyBreakdown(
            @PathVariable UUID workspaceId,
            @RequestParam(defaultValue = "30") int days) {
        return ApiResponse.ok(orderService.getDailyBreakdown(workspaceId, days));
    }
}
