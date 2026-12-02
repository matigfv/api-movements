package api.m2.movements.events;

import lombok.Builder;
@Builder
public record MovementDeletedEvent(Long movementId, Long workspaceId) {
}
