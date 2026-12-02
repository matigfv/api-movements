package api.m2.movements.records.categories;

import lombok.Builder;
import jakarta.validation.constraints.NotNull;

@Builder
public record CategoryMigrateRequest(
        @NotNull Long fromCategoryId,
        @NotNull Long toCategoryId
) {
}
