package api.m2.movements.event.identity;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import java.time.LocalDateTime;

@RegisterReflectionForBinding
@Builder
public record MemberRemovedReceivedEvent(
        Long workspaceId,
        String workspaceName,
        String removedByEmail,
        String removedUserEmail,
        LocalDateTime removedAt) {
}
