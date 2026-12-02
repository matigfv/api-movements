package api.m2.movements.event.identity;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import java.time.LocalDateTime;

@RegisterReflectionForBinding
@Builder
public record InvitationAcceptedReceivedEvent(
        Long invitationId,
        Long workspaceId,
        String workspaceName,
        String acceptedByEmail,
        LocalDateTime acceptedAt) {
}
