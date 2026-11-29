package api.m2.movements.records.identity;

import java.util.List;

public record OnboardingStartRequest(UserToAdd user, List<AddWorkspaceRecord> workspaces) {
}
