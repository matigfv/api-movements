package api.m2.movements.records.identity;

import api.m2.movements.enums.WorkspaceRole;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record WorkspaceSendInvitationDTO(
        Long workspaceId,
        List<String> emails,
        @NotNull(message = "El rol es requerido")
        WorkspaceRole role) {
}
