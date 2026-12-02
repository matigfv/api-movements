package api.m2.movements.dto.movements;

import lombok.Builder;
@Builder
public record MovementFileToAdd(String file, Long workspaceId) {
}
