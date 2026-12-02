package api.m2.movements.records.identity;

import lombok.Builder;
import java.util.List;

@Builder
public record OnboardingStartResponse(UserMe user, List<WorkspaceAdded> workspaces) {
}
