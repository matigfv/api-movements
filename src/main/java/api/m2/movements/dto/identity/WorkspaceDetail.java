package api.m2.movements.dto.identity;

import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

@RegisterReflectionForBinding
public record WorkspaceDetail(Long id, String name, int membersCount, boolean isDefault) {
}
