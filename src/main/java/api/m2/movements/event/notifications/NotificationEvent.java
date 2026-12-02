package api.m2.movements.event.notifications;

import lombok.Builder;
import api.m2.movements.dto.notifications.NotificationRecord;

@Builder
public record NotificationEvent(Long workspaceId, NotificationRecord notification) {
}
