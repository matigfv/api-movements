package api.m2.movements.dto.identity;

import lombok.Builder;
@Builder
public record WorkspaceAdded(Long id, String description) {
}
