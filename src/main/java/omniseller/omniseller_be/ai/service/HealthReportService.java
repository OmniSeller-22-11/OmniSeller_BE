package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.response.HealthReportResponse;

import java.util.UUID;

public interface HealthReportService {

    HealthReportResponse build(UUID workspaceId);
}
