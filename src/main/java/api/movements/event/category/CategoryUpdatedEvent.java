package api.movements.event.category;

import lombok.Builder;
import api.movements.dto.category.CategoryRecord;

@Builder
public record CategoryUpdatedEvent(CategoryRecord category, Long workspaceId) {
}
