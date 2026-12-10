package omniseller.omniseller_be.workspace.repository;

import omniseller.omniseller_be.workspace.entity.Membership;
import omniseller.omniseller_be.workspace.enums.MemberStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {

    Optional<Membership> findByWorkspaceIdAndUserId(UUID workspaceId, UUID userId);

    Optional<Membership> findFirstByUserId(UUID userId);

    List<Membership> findByWorkspaceId(UUID workspaceId);

    long countByWorkspaceId(UUID workspaceId);

    Optional<Membership> findByInviteTokenHash(String inviteTokenHash);

    List<Membership> findByUserIdAndStatus(UUID userId, MemberStatus status);
}
