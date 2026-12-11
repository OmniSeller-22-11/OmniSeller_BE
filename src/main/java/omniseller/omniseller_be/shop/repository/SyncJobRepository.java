package omniseller.omniseller_be.shop.repository;

import omniseller.omniseller_be.shop.entity.SyncJob;
import omniseller.omniseller_be.shop.enums.SyncJobStatus;
import omniseller.omniseller_be.shop.enums.SyncSource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SyncJobRepository extends JpaRepository<SyncJob, Long> {

    Optional<SyncJob> findFirstByShopIdAndSourceAndStatusInOrderByIdDesc(UUID shopId, SyncSource source,
                                                                          Collection<SyncJobStatus> statuses);

    List<SyncJob> findByShopIdOrderByIdDesc(UUID shopId, Pageable pageable);

    Optional<SyncJob> findByIdAndShopId(Long id, UUID shopId);

    List<SyncJob> findByStatusAndHeartbeatAtBefore(SyncJobStatus status, Instant cutoff);

    @Modifying
    @Query("""
        UPDATE SyncJob j
        SET j.totalItems = :total, j.processedItems = :processed, j.failedItems = :failed, j.heartbeatAt = :now
        WHERE j.id = :id AND j.status = :status
        """)
    int updateProgress(@Param("id") Long id,
                       @Param("total") int total,
                       @Param("processed") int processed,
                       @Param("failed") int failed,
                       @Param("now") Instant now,
                       @Param("status") SyncJobStatus status);
}
