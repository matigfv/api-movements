package api.m2.movements.infrastructure.identity;

import api.m2.movements.dto.identity.AcceptRejectInvitationDTO;
import api.m2.movements.dto.identity.AddWorkspaceRecord;
import api.m2.movements.dto.identity.OnboardingStartRequest;
import api.m2.movements.dto.identity.WorkspaceSendInvitationDTO;
import api.m2.movements.dto.identity.OnboardingStartResponse;
import api.m2.movements.dto.identity.UserMe;
import api.m2.movements.dto.identity.WorkspaceAdded;
import api.m2.movements.dto.identity.WorkspaceInvitationDTO;
import api.m2.movements.dto.identity.WorkspaceMemberDTO;
import api.m2.movements.dto.identity.WorkspaceSentInvitationDTO;

import java.util.List;

public interface IdentityGateway {

    OnboardingStartResponse startOnboarding(OnboardingStartRequest request);

    void changeUserFirstLoginStatus(Long userId);

    List<UserMe> getUsersByIds(List<Long> ids);

    UserMe getMe(Long workspaceId);

    List<WorkspaceAdded> createWorkspaces(List<AddWorkspaceRecord> workspaces);

    void setDefaultWorkspace(Long workspaceId);

    List<WorkspaceMemberDTO> getWorkspaces();

    List<WorkspaceInvitationDTO> getInvitations();

    void verifyMembership(Long workspaceId, Long userId);

    void leaveWorkspace(Long workspaceId);

    void removeMember(Long workspaceId, Long userId);

    void markTourAsSeen();

    void sendInvitation(Long workspaceId, WorkspaceSendInvitationDTO body);

    void acceptRejectInvitation(AcceptRejectInvitationDTO body);

    List<WorkspaceSentInvitationDTO> getSentInvitations();

    void cancelInvitation(Long invitationId);
}
