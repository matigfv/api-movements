package api.m2.movements.dto.category;

import lombok.Builder;
import jakarta.validation.constraints.NotNull;

@Builder
public record CategoryMigrateRequest(
        @NotNull Long fromCategoryId,
        @NotNull Long toCategoryId
) {
}
