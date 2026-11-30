package api.m2.movements.events;

import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import api.m2.movements.enums.WorkspaceRole;

import java.time.LocalDateTime;

@RegisterReflectionForBinding
public record InvitationReceivedEvent(
        Long invitationId,
        Long workspaceId,
        String workspaceName,
        String invitedByEmail,
        String invitedUserEmail,
        WorkspaceRole role,
        LocalDateTime createdAt) {
}
