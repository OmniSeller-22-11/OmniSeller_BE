package omniseller.omniseller_be.ads.repository;

import omniseller.omniseller_be.ads.entity.AdCampaign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AdCampaignRepository extends JpaRepository<AdCampaign, UUID> {

    List<AdCampaign> findByWorkspaceId(UUID workspaceId);

    List<AdCampaign> findByShopId(UUID shopId);
}
