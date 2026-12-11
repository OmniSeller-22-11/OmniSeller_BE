package omniseller.omniseller_be.workspace.service;

import omniseller.omniseller_be.workspace.dto.AcceptedInvitation;
import omniseller.omniseller_be.workspace.dto.request.AcceptInvitationRequest;
import omniseller.omniseller_be.workspace.dto.request.InviteMemberRequest;
import omniseller.omniseller_be.workspace.dto.request.UpdatePermissionRequest;
import omniseller.omniseller_be.workspace.dto.response.InvitationResponse;
import omniseller.omniseller_be.workspace.dto.response.MembershipResponse;

import java.util.List;
import java.util.UUID;

public interface WorkspaceService {

    List<MembershipResponse> getMembers(UUID workspaceId);

    List<String> ownerEmails(UUID workspaceId);

    MembershipResponse inviteMember(UUID workspaceId, InviteMemberRequest request);

    MembershipResponse resendInvite(UUID workspaceId, UUID membershipId);

    MembershipResponse updatePermissions(UUID workspaceId, UUID membershipId, UpdatePermissionRequest request);

    void removeMember(UUID workspaceId, UUID membershipId);

    InvitationResponse getInvitation(String token);

    AcceptedInvitation acceptInvitation(AcceptInvitationRequest request, UUID currentUserId);
}
