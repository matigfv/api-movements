package api.m2.movements.event.category;

import lombok.Builder;
import api.m2.movements.dto.category.CategoryRecord;

@Builder
public record CategoryUpdatedEvent(CategoryRecord category, Long workspaceId) {
}
