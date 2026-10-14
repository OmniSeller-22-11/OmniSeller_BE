package omniseller.omniseller_be.workspace.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import omniseller.omniseller_be.workspace.enums.MemberRole;

import java.util.List;
import java.util.UUID;

public record InviteMemberRequest(
    @Email String email,
    @NotNull MemberRole role,
    List<UUID> shopIds
) {}
