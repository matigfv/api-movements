package api.movements.event.notifications;

import lombok.Builder;
import api.movements.dto.notifications.NotificationRecord;

@Builder
public record NotificationEvent(Long workspaceId, NotificationRecord notification) {
}
