package omniseller.omniseller_be.site.repository;

import omniseller.omniseller_be.site.entity.SiteAsset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SiteAssetRepository extends JpaRepository<SiteAsset, UUID> {
}
