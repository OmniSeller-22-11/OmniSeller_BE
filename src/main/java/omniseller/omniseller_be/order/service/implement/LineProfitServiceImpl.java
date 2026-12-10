package omniseller.omniseller_be.order.service.implement;

import omniseller.omniseller_be.order.dto.LineCost;
import omniseller.omniseller_be.order.dto.LineProfits;
import omniseller.omniseller_be.order.dto.ReportRawData;
import omniseller.omniseller_be.order.service.LineProfitService;
import omniseller.omniseller_be.product.dto.request.PricingRequest;
import omniseller.omniseller_be.product.dto.response.PricingResponse;
import omniseller.omniseller_be.product.service.PricingService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

@Service
public class LineProfitServiceImpl implements LineProfitService {

    private final PricingService pricingService;

    public LineProfitServiceImpl(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    @Override
    public LineProfits profits(UUID workspaceId, List<LineCost> lines) {
        Map<UUID, List<Integer>> costedByShop = new LinkedHashMap<>();
        for (int index = 0; index < lines.size(); index++) {
            LineCost line = lines.get(index);
            if (line.costOfGoods() != null && line.units() > 0 && line.revenue() > 0 && line.orders() > 0) {
                costedByShop.computeIfAbsent(line.shopId(), shop -> new ArrayList<>()).add(index);
            }
        }
        Long[] profits = new Long[lines.size()];
        TreeSet<String> missing = new TreeSet<>();
        costedByShop.forEach((shopId, indexes) -> {
            List<PricingRequest> requests = indexes.stream().map(index -> request(lines.get(index))).toList();
            List<PricingResponse> priced = pricingService.calculateAll(workspaceId, shopId, requests);
            for (int position = 0; position < indexes.size(); position++) {
                PricingResponse response = priced.get(position);
                LineCost line = lines.get(indexes.get(position));
                profits[indexes.get(position)] = response.breakdown().contributionMargin() * line.orders();
                response.missingFeeTypes().forEach(type -> missing.add(type.toJson()));
            }
        });
        List<ReportRawData.LineRow> rows = new ArrayList<>(lines.size());
        for (int index = 0; index < lines.size(); index++) {
            LineCost line = lines.get(index);
            rows.add(new ReportRawData.LineRow(line.date(), line.shopId(), line.productId(), line.sku(), line.name(),
                line.units(), line.revenue(), profits[index]));
        }
        return new LineProfits(rows, List.copyOf(missing));
    }

    private static PricingRequest request(LineCost line) {
        long orderValue = divide(line.revenue(), line.orders());
        long costPerOrder = BigDecimal.valueOf(line.costOfGoods()).multiply(BigDecimal.valueOf(line.units()))
            .divide(BigDecimal.valueOf(line.orders()), 0, RoundingMode.HALF_UP).longValueExact();
        return new PricingRequest(line.shopId(), Math.max(1, orderValue), costPerOrder,
            line.shippingCost() == null ? 0L : line.shippingCost(), null, null, null, null, null, null);
    }

    private static long divide(long value, long by) {
        return BigDecimal.valueOf(value).divide(BigDecimal.valueOf(by), 0, RoundingMode.HALF_UP).longValueExact();
    }
}
