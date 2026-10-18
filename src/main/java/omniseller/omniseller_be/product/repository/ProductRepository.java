package omniseller.omniseller_be.product.repository;

import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.enums.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByIdAndWorkspaceId(UUID id, UUID workspaceId);

    Page<Product> findByWorkspaceId(UUID workspaceId, Pageable pageable);

    Page<Product> findByWorkspaceIdAndStatus(UUID workspaceId, ProductStatus status, Pageable pageable);

    Page<Product> findByWorkspaceIdAndNameContainingIgnoreCase(UUID workspaceId, String name, Pageable pageable);

    Page<Product> findByWorkspaceIdAndSkuContainingIgnoreCase(UUID workspaceId, String sku, Pageable pageable);
}
