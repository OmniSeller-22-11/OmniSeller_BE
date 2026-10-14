package omniseller.omniseller_be.product.repository;

import omniseller.omniseller_be.product.entity.ProductListing;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProductListingRepository extends JpaRepository<ProductListing, UUID> {

    List<ProductListing> findByShopIdAndIsSynced(UUID shopId, boolean isSynced);

    List<ProductListing> findByProductId(UUID productId);
}
