package omniseller.omniseller_be.shop.repository;

import omniseller.omniseller_be.shop.entity.Shop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShopRepository extends JpaRepository<Shop, UUID> {

    Optional<Shop> findByIdAndWorkspaceId(UUID id, UUID workspaceId);

    List<Shop> findByWorkspaceId(UUID workspaceId);

    long countByWorkspaceId(UUID workspaceId);

    @Transactional
    @Modifying
    @Query("""
        UPDATE Shop shop SET shop.syncAlertedAt = :now
        WHERE shop.id = :shopId AND (shop.syncAlertedAt IS NULL OR shop.syncAlertedAt < :cutoff)
        """)
    int claimSyncAlert(@Param("shopId") UUID shopId, @Param("now") Instant now, @Param("cutoff") Instant cutoff);
}
