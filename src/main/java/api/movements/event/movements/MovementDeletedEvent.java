package api.movements.event.movements;

import lombok.Builder;
@Builder
public record MovementDeletedEvent(Long movementId, Long workspaceId) {
}
