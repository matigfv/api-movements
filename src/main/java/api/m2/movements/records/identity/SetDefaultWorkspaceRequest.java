package api.m2.movements.records.identity;

import jakarta.validation.constraints.NotNull;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

/** Body of api-identity's {@code PUT /v1/workspaces/default}. Only ever serialized towards identity,
 * so the annotation is what keeps its reflection metadata in the native image. */
@RegisterReflectionForBinding
public record SetDefaultWorkspaceRequest(
        @NotNull(message = "El id del workspace es requerido")
        Long workspaceId) {
}
