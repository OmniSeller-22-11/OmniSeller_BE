package omniseller.omniseller_be.content.repository;

import omniseller.omniseller_be.content.entity.ContentCheck;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ContentCheckRepository extends JpaRepository<ContentCheck, UUID> {

    List<ContentCheck> findByProductListingProductWorkspaceId(UUID workspaceId);

    List<ContentCheck> findByProductListingId(UUID productListingId);
}
