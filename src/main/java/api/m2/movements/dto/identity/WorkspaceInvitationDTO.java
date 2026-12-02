package api.m2.movements.dto.identity;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import api.m2.movements.domain.identity.InvitationStatus;
import api.m2.movements.domain.identity.WorkspaceRole;

import java.io.Serializable;
import java.time.LocalDateTime;

@RegisterReflectionForBinding
@Builder
public record WorkspaceInvitationDTO(
        Long id,
        Long workspaceId,
        String workspaceName,
        String invitedByEmail,
        InvitationStatus status,
        WorkspaceRole role,
        LocalDateTime createdAt) implements Serializable {
}
