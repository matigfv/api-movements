package api.m2.movements.infrastructure.identity;

import api.m2.movements.shared.websocket.WebSocketMessageService;

import api.m2.movements.shared.websocket.WebSocketTopics;
import api.m2.movements.shared.websocket.EventType;
import api.m2.movements.event.identity.MemberRemovedReceivedEvent;
import api.m2.movements.application.identity.IdentityCacheInvalidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import static api.m2.movements.shared.config.RabbitConfig.QUEUE_MEMBER_REMOVED;

@Slf4j
@Service
public class WorkspaceMembershipPublishServiceWebSocket extends WebSocketMessageService {

    private final IdentityCacheInvalidator identityCacheInvalidator;

    public WorkspaceMembershipPublishServiceWebSocket(SimpMessagingTemplate messagingTemplate,
                                                      IdentityCacheInvalidator identityCacheInvalidator) {
        super(messagingTemplate);
        this.identityCacheInvalidator = identityCacheInvalidator;
    }

    @RabbitListener(queues = QUEUE_MEMBER_REMOVED)
    public void onMemberRemoved(MemberRemovedReceivedEvent event) {
        log.debug("{} fue eliminado del workspace {} (por {})",
                event.removedUserEmail(), event.workspaceId(), event.removedByEmail());
        identityCacheInvalidator.invalidateAuthorization();
        this.publish(event, WebSocketTopics.membershipRemoved(event.removedUserEmail()), EventType.WORKSPACE_LEFT);
    }
}
