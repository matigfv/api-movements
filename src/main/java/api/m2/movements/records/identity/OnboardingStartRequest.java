package api.m2.movements.records.identity;

import lombok.Builder;
import java.util.List;

@Builder
public record OnboardingStartRequest(UserToAdd user, List<AddWorkspaceRecord> workspaces) {
}
