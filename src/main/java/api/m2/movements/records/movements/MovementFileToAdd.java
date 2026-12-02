package api.m2.movements.records.movements;

import lombok.Builder;
@Builder
public record MovementFileToAdd(String file, Long workspaceId) {
}
