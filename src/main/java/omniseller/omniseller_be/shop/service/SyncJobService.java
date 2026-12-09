package omniseller.omniseller_be.shop.service;

import omniseller.omniseller_be.shop.dto.response.SyncJobResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface SyncJobService {

    SyncJobResponse requestSync(UUID workspaceId, UUID shopId);

    SyncJobResponse importFile(UUID workspaceId, UUID shopId, String reportType, MultipartFile file);

    List<SyncJobResponse> listJobs(UUID workspaceId, UUID shopId);

    SyncJobResponse getJob(UUID workspaceId, UUID shopId, Long jobId);
}
