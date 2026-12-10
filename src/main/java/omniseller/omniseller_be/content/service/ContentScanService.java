package omniseller.omniseller_be.content.service;

import omniseller.omniseller_be.content.dto.request.ContentScanRequest;
import omniseller.omniseller_be.content.dto.response.ContentScanResponse;

import java.util.UUID;

public interface ContentScanService {

    ContentScanResponse scan(UUID workspaceId, ContentScanRequest request);
}
