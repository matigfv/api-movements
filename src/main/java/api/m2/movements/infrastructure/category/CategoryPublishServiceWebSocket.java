package api.m2.movements.infrastructure.category;

import api.m2.movements.shared.websocket.WebSocketMessageService;

import api.m2.movements.shared.websocket.WebSocketTopics;
import api.m2.movements.shared.websocket.EventType;
import api.m2.movements.event.category.CategoryUpdatedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Service
@Order(1)
public class CategoryPublishServiceWebSocket extends WebSocketMessageService {

    public CategoryPublishServiceWebSocket(SimpMessagingTemplate messagingTemplate) {
        super(messagingTemplate);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishCategoryUpdated(CategoryUpdatedEvent event) {
        this.publish(
            event.category(),
            WebSocketTopics.categoriesUpdate(event.workspaceId()),
            EventType.CATEGORY_UPDATED
        );
    }
}
