package omniseller.omniseller_be.auth.repository;

import omniseller.omniseller_be.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;

import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    void deleteByUser_Id(UUID userId);

    @Modifying
    void deleteByUser_IdAndWorkspace_Id(UUID userId, UUID workspaceId);
}
