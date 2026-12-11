package omniseller.omniseller_be.order.dto.response;

import java.time.LocalDate;
import java.util.List;

public record ProductSalesReport(
    LocalDate from,
    LocalDate to,
    int days,
    List<ProductSales> rows,
    List<String> missingFeeTypes
) {
}
