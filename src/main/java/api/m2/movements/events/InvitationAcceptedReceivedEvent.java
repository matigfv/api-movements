package api.m2.movements.events;

import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import java.time.LocalDateTime;

@RegisterReflectionForBinding
public record InvitationAcceptedReceivedEvent(
        Long invitationId,
        Long workspaceId,
        String workspaceName,
        String acceptedByEmail,
        LocalDateTime acceptedAt) {
}
