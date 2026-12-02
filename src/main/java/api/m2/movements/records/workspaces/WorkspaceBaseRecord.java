package api.m2.movements.records.workspaces;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

@RegisterReflectionForBinding
@Builder
public record WorkspaceBaseRecord(Long id, String name) {
}
