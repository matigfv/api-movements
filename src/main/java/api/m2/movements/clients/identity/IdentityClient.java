package api.m2.movements.clients.identity;

import api.m2.movements.records.identity.AcceptRejectInvitationDTO;
import api.m2.movements.records.identity.WorkspaceSendInvitationDTO;
import api.m2.movements.records.identity.AddWorkspaceRecord;
import api.m2.movements.records.identity.OnboardingStartRequest;
import api.m2.movements.records.identity.OnboardingStartResponse;
import api.m2.movements.records.identity.SetDefaultWorkspaceRequest;
import api.m2.movements.records.identity.WorkspaceAdded;
import api.m2.movements.records.identity.WorkspaceInvitationDTO;
import api.m2.movements.records.identity.WorkspaceSentInvitationDTO;
import api.m2.movements.records.identity.WorkspaceMemberDTO;
import api.m2.movements.records.identity.UserMe;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PatchExchange;
import org.springframework.web.service.annotation.PostExchange;
import org.springframework.web.service.annotation.PutExchange;

import java.util.List;

@HttpExchange
public interface IdentityClient {

    @PostExchange("/v1/onboarding/start")
    OnboardingStartResponse startOnboarding(@RequestBody OnboardingStartRequest request);

    @PatchExchange("/v1/onboarding/{userId}/first-login")
    void changeUserFirstLoginStatus(@PathVariable Long userId);

    @GetExchange("/v1/users")
    List<UserMe> getUsersByIds(@RequestParam List<Long> ids);

    @GetExchange("/v1/users/me")
    UserMe getMe(@RequestParam(required = false) Long workspaceId);

    @PostExchange("/v1/workspaces")
    List<WorkspaceAdded> createWorkspaces(@RequestBody List<AddWorkspaceRecord> workspaces);

    /** Sets the caller's default workspace for this app (identity reads the app from the JWT). */
    @PutExchange("/v1/workspaces/default")
    void setDefaultWorkspace(@RequestBody SetDefaultWorkspaceRequest request);

    @GetExchange("/v1/workspaces/members")
    List<WorkspaceMemberDTO> getWorkspaces();

    @GetExchange("/v1/invitations")
    List<WorkspaceInvitationDTO> getInvitations();

    @GetExchange("/v1/workspaces/{workspaceId}/members/{userId}")
    void verifyMembership(@PathVariable Long workspaceId, @PathVariable Long userId);

    @DeleteExchange("/v1/workspaces/{workspaceId}")
    void leaveWorkspace(@PathVariable Long workspaceId);

    @DeleteExchange("/v1/workspaces/{workspaceId}/members/{userId}")
    void removeMember(@PathVariable Long workspaceId, @PathVariable Long userId);

    @PutExchange("/v1/onboarding/tour")
    void markTourAsSeen();

    @PostExchange("/v1/invitations/{workspaceId}")
    void sendInvitation(@PathVariable  Long workspaceId, @RequestBody WorkspaceSendInvitationDTO body);

    @PatchExchange("/v1/invitations")
    void acceptRejectInvitation(@RequestBody AcceptRejectInvitationDTO body);

    @GetExchange("/v1/invitations/sent")
    List<WorkspaceSentInvitationDTO> getSentInvitations();

    @DeleteExchange("/v1/invitations/{invitationId}")
    void cancelInvitation(@PathVariable Long invitationId);
}
