package api.m2.movements.infrastructure.subscriptions;

import api.m2.movements.shared.websocket.WebSocketMessageService;

import api.m2.movements.shared.websocket.WebSocketTopics;
import api.m2.movements.shared.websocket.EventType;
import api.m2.movements.event.subscriptions.ServiceAddedEvent;
import api.m2.movements.event.subscriptions.ServiceDeletedEvent;
import api.m2.movements.event.subscriptions.ServicePaidEvent;
import api.m2.movements.event.subscriptions.ServiceUpdatedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Service
@Order(1)
public class ServicePublishServiceWebSocket extends WebSocketMessageService {

    public ServicePublishServiceWebSocket(SimpMessagingTemplate messagingTemplate) {
        super(messagingTemplate);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishServicePaid(ServicePaidEvent event) {
        var dto = event.subscription();
        this.publish(dto, WebSocketTopics.servicesUpdate(dto.workspaceId()), EventType.SERVICE_PAID);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishUpdateService(ServiceUpdatedEvent event) {
        var dto = event.subscription();
        this.publish(dto, WebSocketTopics.servicesUpdate(dto.workspaceId()), EventType.SERVICE_UPDATED);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishNewService(ServiceAddedEvent event) {
        var dto = event.subscription();
        this.publish(dto, WebSocketTopics.servicesNew(dto.workspaceId()), EventType.SERVICE_PAID);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishDeleteService(ServiceDeletedEvent event) {
        var dto = event.subscription();
        this.publish(dto, WebSocketTopics.servicesRemove(dto.workspaceId()), EventType.SERVICE_DELETED);
    }
}
