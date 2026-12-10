package omniseller.omniseller_be.product.repository;

import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.enums.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;
import java.util.Collection;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByIdAndWorkspaceId(UUID id, UUID workspaceId);

    @Query("""
        SELECT COUNT(p) FROM Product p
        WHERE p.workspace.id = :workspaceId
          AND NOT EXISTS (SELECT 1 FROM ProductListing listing WHERE listing.product = p)
        """)
    long countUnlisted(@Param("workspaceId") UUID workspaceId);

    Page<Product> findByWorkspaceId(UUID workspaceId, Pageable pageable);

    Page<Product> findByWorkspaceIdAndStatus(UUID workspaceId, ProductStatus status, Pageable pageable);

    Page<Product> findByWorkspaceIdAndNameContainingIgnoreCase(UUID workspaceId, String name, Pageable pageable);

    Page<Product> findByWorkspaceIdAndSkuContainingIgnoreCase(UUID workspaceId, String sku, Pageable pageable);

    @Query("""
        SELECT p FROM Product p
        WHERE p.workspace.id = :workspaceId
          AND (:search = '' OR LOWER(p.name) LIKE CONCAT('%', :search, '%') OR LOWER(p.sku) LIKE CONCAT('%', :search, '%'))
          AND (:restrict = false
               OR EXISTS (SELECT l.id FROM ProductListing l WHERE l.product.id = p.id AND l.shop.id IN :shopIds)
               OR (:includeUnlisted = true AND NOT EXISTS (SELECT u.id FROM ProductListing u WHERE u.product.id = p.id)))
        """)
    Page<Product> search(@Param("workspaceId") UUID workspaceId,
                         @Param("search") String search,
                         @Param("restrict") boolean restrict,
                         @Param("shopIds") Collection<UUID> shopIds,
                         @Param("includeUnlisted") boolean includeUnlisted,
                         Pageable pageable);
}
