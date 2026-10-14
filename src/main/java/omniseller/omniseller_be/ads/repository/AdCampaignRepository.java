package omniseller.omniseller_be.ads.repository;

import omniseller.omniseller_be.ads.entity.AdCampaign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AdCampaignRepository extends JpaRepository<AdCampaign, UUID> {
}
