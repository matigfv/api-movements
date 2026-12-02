package api.m2.movements.infrastructure.identity;

import api.m2.movements.shared.websocket.WebSocketMessageService;

import api.m2.movements.dto.identity.WorkspaceInvitationDTO;
import api.m2.movements.shared.websocket.WebSocketTopics;
import api.m2.movements.shared.websocket.EventType;
import api.m2.movements.domain.identity.InvitationStatus;
import api.m2.movements.event.identity.InvitationAcceptedReceivedEvent;
import api.m2.movements.event.identity.InvitationReceivedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import static api.m2.movements.shared.config.RabbitConfig.QUEUE_INVITATION_ACCEPTED;
import static api.m2.movements.shared.config.RabbitConfig.QUEUE_INVITATION_RECEIVED;

@Slf4j
@Service
public class InvitationPublishServiceWebSocket extends WebSocketMessageService {

    public InvitationPublishServiceWebSocket(SimpMessagingTemplate messagingTemplate) {
        super(messagingTemplate);
    }

    @RabbitListener(queues = QUEUE_INVITATION_RECEIVED)
    public void onInvitationReceived(InvitationReceivedEvent event) {
        log.debug("Invitación recibida desde api-identity para {}", event.invitedUserEmail());
        var invitationDTO = WorkspaceInvitationDTO.builder()
                .id(event.invitationId())
                .workspaceId(event.workspaceId())
                .workspaceName(event.workspaceName())
                .invitedByEmail(event.invitedByEmail())
                .status(InvitationStatus.PENDING)
                .role(event.role())
                .createdAt(event.createdAt())
                .build();
        this.publish(invitationDTO, WebSocketTopics.invitationsNew(event.invitedUserEmail()), EventType.INVITATION_ADDED);
    }

    @RabbitListener(queues = QUEUE_INVITATION_ACCEPTED)
    public void onInvitationAccepted(InvitationAcceptedReceivedEvent event) {
        log.debug("Invitación {} aceptada por {} en workspace {}",
                event.invitationId(), event.acceptedByEmail(), event.workspaceId());
        this.publish(event, WebSocketTopics.workspaceMembersUpdate(event.workspaceId()), EventType.MEMBERSHIP_UPDATED);
    }
}
