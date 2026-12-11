package omniseller.omniseller_be.workspace.repository;

import omniseller.omniseller_be.workspace.entity.MembershipShop;
import omniseller.omniseller_be.workspace.entity.MembershipShopId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MembershipShopRepository extends JpaRepository<MembershipShop, MembershipShopId> {

    List<MembershipShop> findByMembershipId(UUID membershipId);

    void deleteByMembershipId(UUID membershipId);
}
