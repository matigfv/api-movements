package api.m2.movements.dto.identity;

import lombok.Builder;
import api.m2.movements.domain.identity.InvitationStatus;
import api.m2.movements.domain.identity.WorkspaceRole;

import java.io.Serializable;
import java.time.LocalDateTime;

@Builder
public record WorkspaceSentInvitationDTO(
        Long id,
        Long workspaceId,
        String workspaceName,
        String invitedUserEmail,
        InvitationStatus status,
        WorkspaceRole role,
        LocalDateTime createdAt) implements Serializable {
}
