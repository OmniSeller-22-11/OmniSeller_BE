package omniseller.omniseller_be.ai.repository;

import omniseller.omniseller_be.ai.entity.AiInteraction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AiInteractionRepository extends JpaRepository<AiInteraction, UUID> {

    List<AiInteraction> findByMembershipIdOrderByCreatedAtDesc(UUID membershipId);

    Page<AiInteraction> findByMembershipIdOrderByCreatedAtDesc(UUID membershipId, Pageable pageable);

    boolean existsByIdAndMembershipId(UUID id, UUID membershipId);

    @Query("SELECT a FROM AiInteraction a WHERE a.membership.id = :mid " +
           "AND (LOWER(a.userQuestion) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(a.contextLabel) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY a.createdAt DESC")
    Page<AiInteraction> searchByMembership(@Param("mid") UUID membershipId,
                                           @Param("search") String search,
                                           Pageable pageable);
}
