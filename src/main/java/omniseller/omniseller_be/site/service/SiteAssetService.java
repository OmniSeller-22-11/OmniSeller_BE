package omniseller.omniseller_be.site.service;

import omniseller.omniseller_be.site.dto.response.SiteAssetFile;
import omniseller.omniseller_be.site.dto.response.SiteAssetResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public interface SiteAssetService {

    SiteAssetResponse upload(UUID userId, MultipartFile file);

    SiteAssetFile getAsset(UUID assetId);
}
