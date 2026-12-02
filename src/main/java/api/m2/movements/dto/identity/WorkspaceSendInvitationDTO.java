package api.m2.movements.dto.identity;

import api.m2.movements.domain.identity.WorkspaceRole;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record WorkspaceSendInvitationDTO(
        Long workspaceId,
        List<String> emails,
        @NotNull(message = "El rol es requerido")
        WorkspaceRole role) {
}
