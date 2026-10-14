package omniseller.omniseller_be.content.repository;

import omniseller.omniseller_be.content.entity.ContentCheck;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ContentCheckRepository extends JpaRepository<ContentCheck, UUID> {
}
