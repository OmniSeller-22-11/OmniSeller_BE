package omniseller.omniseller_be.shop.repository;

import omniseller.omniseller_be.shop.entity.SyncImportFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SyncImportFileRepository extends JpaRepository<SyncImportFile, Long> {

    Optional<SyncImportFile> findByJobId(Long jobId);

    @Modifying
    @Query("DELETE FROM SyncImportFile f WHERE f.job.id = :jobId")
    int deleteByJobId(@Param("jobId") Long jobId);
}
