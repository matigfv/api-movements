package api.m2.movements.events;

public record CategoryCorrectedEvent(Long workspaceId, String movementDescription, Long categoryId) {
}
