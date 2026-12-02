package api.m2.movements.dto.identity;

import lombok.Builder;
import java.util.List;

@Builder
public record OnboardingStartResponse(UserMe user, List<WorkspaceAdded> workspaces) {
}
