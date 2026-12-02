package api.m2.movements.records.categories;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

@RegisterReflectionForBinding
@Builder
public record CategoryRecord(
        Long id,
        String description,
        boolean isActive,
        boolean isDeletable,
        String iconName,
        String iconColor
) {
}
