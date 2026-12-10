package omniseller.omniseller_be.order.service;

import omniseller.omniseller_be.order.dto.ReportRawData;
import omniseller.omniseller_be.order.dto.response.ReportBreakdownResponse;

public interface ReportBreakdownCalculator {

    ReportBreakdownResponse calculate(ReportRawData data);
}
