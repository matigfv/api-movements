package api.m2.movements.dto.identity;

import lombok.Builder;
import api.m2.movements.domain.identity.WorkspaceRole;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Builder
public record WorkspaceMemberDTO(
        Long id,
        Long workspaceId,
        String workspaceName,
        Metadata metadata) implements Serializable {

    @Builder
    public record Metadata(
            List<MemberDetail> memberDetails,
            WorkspaceRole role,
            LocalDateTime joinedAt,
            Boolean isDefault) implements Serializable {
    }

    public record MemberDetail(Long userId, String email, WorkspaceRole role) implements Serializable {
    }
}
