package api.m2.movements.infrastructure.notifications;

import api.m2.movements.shared.websocket.WebSocketMessageService;

import api.m2.movements.shared.websocket.WebSocketTopics;
import api.m2.movements.shared.websocket.EventType;
import api.m2.movements.event.notifications.NotificationEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Service
@Order(1)
public class NotificationPublishServiceWebSocket extends WebSocketMessageService {

    public NotificationPublishServiceWebSocket(SimpMessagingTemplate messagingTemplate) {
        super(messagingTemplate);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishNotification(NotificationEvent event) {
        this.publish(event.notification(), WebSocketTopics.notificationsNew(event.workspaceId()), EventType.NOTIFICATION_NEW);
    }
}
