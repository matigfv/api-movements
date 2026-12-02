package api.m2.movements.records.identity;

import lombok.Builder;
import jakarta.validation.constraints.NotNull;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

@RegisterReflectionForBinding
@Builder
public record SetDefaultWorkspaceRequest(
        @NotNull(message = "El id del workspace es requerido")
        Long workspaceId) {
}
