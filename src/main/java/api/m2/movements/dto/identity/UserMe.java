package api.m2.movements.dto.identity;

import lombok.Builder;
import api.m2.movements.domain.identity.WorkspaceRole;
import api.m2.movements.dto.balance.PendingMonthlySummary;
import lombok.With;

import java.util.List;

@With
@Builder
public record UserMe(
        Long id,
        String email,
        String givenName,
        String familyName,
        String userType,
        Metadata metadata
) {
    @With
    @Builder
    public record Metadata(
            boolean isFirstLogin,
            boolean hasSeenTour,
            List<String> userRole,
            WorkspaceRole workspaceRole,
            PendingMonthlySummary pendingMonthlySummary,
            Long defaultWorkspaceId
    ) {
        public Metadata(boolean isFirstLogin, boolean hasSeenTour, List<String> userRole, WorkspaceRole workspaceRole) {
            this(isFirstLogin, hasSeenTour, userRole, workspaceRole, null, null);
        }
    }
}
