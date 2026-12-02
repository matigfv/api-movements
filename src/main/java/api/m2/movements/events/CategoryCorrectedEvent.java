package api.m2.movements.events;

import lombok.Builder;
@Builder
public record CategoryCorrectedEvent(Long workspaceId, String movementDescription, Long categoryId) {
}
