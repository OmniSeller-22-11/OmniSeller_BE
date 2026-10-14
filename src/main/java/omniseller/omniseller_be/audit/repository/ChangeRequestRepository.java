package omniseller.omniseller_be.audit.repository;

import omniseller.omniseller_be.audit.entity.ChangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ChangeRequestRepository extends JpaRepository<ChangeRequest, UUID> {
}
