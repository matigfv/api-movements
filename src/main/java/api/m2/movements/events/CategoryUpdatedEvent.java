package api.m2.movements.events;

import lombok.Builder;
import api.m2.movements.records.categories.CategoryRecord;

@Builder
public record CategoryUpdatedEvent(CategoryRecord category, Long workspaceId) {
}
