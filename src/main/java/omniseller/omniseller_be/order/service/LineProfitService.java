package omniseller.omniseller_be.order.service;

import omniseller.omniseller_be.order.dto.LineCost;
import omniseller.omniseller_be.order.dto.LineProfits;

import java.util.List;
import java.util.UUID;

public interface LineProfitService {

    LineProfits profits(UUID workspaceId, List<LineCost> lines);
}
