package api.movements.infrastructure.identity;

import api.movements.shared.websocket.WebSocketTopics;
import api.movements.shared.websocket.EventType;
import api.movements.dto.identity.WorkspaceDetail;
import api.movements.shared.websocket.WebSocketMessageService;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class WorkspacePublishServiceWebSocket extends WebSocketMessageService {

    public WorkspacePublishServiceWebSocket(SimpMessagingTemplate messagingTemplate) {
        super(messagingTemplate);
    }

    public void publishWorkspaceMembershipUpdated(WorkspaceDetail workspaceDetail, String keycloakSubject) {
        this.publish(workspaceDetail, WebSocketTopics.workspacesDefault(keycloakSubject),
                EventType.MEMBERSHIP_UPDATED);
    }
}
