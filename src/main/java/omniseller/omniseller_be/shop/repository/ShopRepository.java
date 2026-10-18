package omniseller.omniseller_be.shop.repository;

import omniseller.omniseller_be.shop.entity.Shop;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShopRepository extends JpaRepository<Shop, UUID> {

    Optional<Shop> findByIdAndWorkspaceId(UUID id, UUID workspaceId);

    List<Shop> findByWorkspaceId(UUID workspaceId);

    long countByWorkspaceId(UUID workspaceId);
}
