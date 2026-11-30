package api.m2.movements.events;

import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import java.time.LocalDateTime;

@RegisterReflectionForBinding
public record MemberRemovedReceivedEvent(
        Long workspaceId,
        String workspaceName,
        String removedByEmail,
        String removedUserEmail,
        LocalDateTime removedAt) {
}
