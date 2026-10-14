package omniseller.omniseller_be.shop.repository;

import omniseller.omniseller_be.shop.entity.SyncJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SyncJobRepository extends JpaRepository<SyncJob, Long> {

    Optional<SyncJob> findFirstByShopIdOrderByStartedAtDesc(UUID shopId);
}
