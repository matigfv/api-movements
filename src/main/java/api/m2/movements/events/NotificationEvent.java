package api.m2.movements.events;

import lombok.Builder;
import api.m2.movements.records.notifications.NotificationRecord;

@Builder
public record NotificationEvent(Long workspaceId, NotificationRecord notification) {
}
