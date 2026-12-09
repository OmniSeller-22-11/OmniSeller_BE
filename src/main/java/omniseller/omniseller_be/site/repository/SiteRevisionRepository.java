package omniseller.omniseller_be.site.repository;

import omniseller.omniseller_be.site.entity.SiteRevision;
import omniseller.omniseller_be.site.enums.SiteRevisionStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SiteRevisionRepository extends JpaRepository<SiteRevision, UUID> {

    Optional<SiteRevision> findFirstByStatus(SiteRevisionStatus status);

    @EntityGraph(attributePaths = "createdBy")
    List<SiteRevision> findByStatusInOrderByPublishedAtDesc(Collection<SiteRevisionStatus> statuses, Pageable pageable);
}
