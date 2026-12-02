package api.m2.movements.event.category;

import lombok.Builder;
@Builder
public record CategoryCorrectedEvent(Long workspaceId, String movementDescription, Long categoryId) {
}
