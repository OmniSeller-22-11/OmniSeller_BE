package omniseller.omniseller_be.workspace.service;

import omniseller.omniseller_be.workspace.dto.request.InviteMemberRequest;
import omniseller.omniseller_be.workspace.dto.request.UpdatePermissionRequest;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse;

import java.util.List;
import java.util.UUID;

public interface WorkspaceService {

    List<MembershipResponse> getMembers(UUID workspaceId);

    MembershipResponse inviteMember(UUID workspaceId, InviteMemberRequest request);

    void updatePermissions(UUID workspaceId, UUID membershipId, UpdatePermissionRequest request);

    void removeMember(UUID workspaceId, UUID membershipId);
}
