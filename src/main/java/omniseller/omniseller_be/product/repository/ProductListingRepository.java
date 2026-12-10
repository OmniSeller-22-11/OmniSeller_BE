package omniseller.omniseller_be.product.repository;

import omniseller.omniseller_be.product.entity.ProductListing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductListingRepository extends JpaRepository<ProductListing, UUID> {

    @Query("SELECT listing FROM ProductListing listing WHERE listing.id = :id AND listing.product.workspace.id = :workspaceId")
    Optional<ProductListing> findByIdAndWorkspaceId(@Param("id") UUID id, @Param("workspaceId") UUID workspaceId);

    List<ProductListing> findByShopIdAndIsSynced(UUID shopId, boolean isSynced);

    List<ProductListing> findByProductId(UUID productId);

    @Query("SELECT DISTINCT listing.shop.id FROM ProductListing listing WHERE listing.product.id = :productId")
    List<UUID> findShopIdsByProductId(@Param("productId") UUID productId);
}
