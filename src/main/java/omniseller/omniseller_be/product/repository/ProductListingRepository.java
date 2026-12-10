package omniseller.omniseller_be.product.repository;

import omniseller.omniseller_be.product.entity.ProductListing;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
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

    @Query("""
        SELECT listing FROM ProductListing listing
        JOIN FETCH listing.product product
        JOIN FETCH listing.shop shop
        WHERE product.workspace.id = :workspaceId
          AND (:restrict = false OR shop.id IN :shopIds)
        ORDER BY product.name, shop.shopName, listing.id
        """)
    List<ProductListing> findWithProductAndShop(@Param("workspaceId") UUID workspaceId,
                                                @Param("restrict") boolean restrict,
                                                @Param("shopIds") Collection<UUID> shopIds,
                                                Pageable pageable);
}
