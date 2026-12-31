package api.movements.dto.identity;

import api.movements.domain.identity.WorkspaceRole;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record WorkspaceSendInvitationDTO(
        Long workspaceId,
        List<String> emails,
        @NotNull(message = "El rol es requerido")
        WorkspaceRole role) {
}
