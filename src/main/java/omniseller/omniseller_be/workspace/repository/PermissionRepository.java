package omniseller.omniseller_be.workspace.repository;

import omniseller.omniseller_be.workspace.entity.Permission;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PermissionRepository extends JpaRepository<Permission, UUID> {

    List<Permission> findByMembershipId(UUID membershipId);

    Optional<Permission> findByMembershipIdAndModule(UUID membershipId, PermissionModule module);

    void deleteByMembershipId(UUID membershipId);
}
