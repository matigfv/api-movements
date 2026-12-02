package api.m2.movements.application.notifications;

import api.m2.movements.domain.notifications.NotificationSeverity;
import api.m2.movements.event.notifications.NotificationEvent;
import api.m2.movements.dto.notifications.NotificationRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final ApplicationEventPublisher eventPublisher;

    public void publish(Long workspaceId, String title, String message, NotificationSeverity severity) {
        var notification = NotificationRecord.builder()
                .id(UUID.randomUUID().toString())
                .title(title)
                .message(message)
                .severity(severity)
                .createdAt(LocalDateTime.now(ZoneOffset.UTC))
                .build();
        eventPublisher.publishEvent(NotificationEvent.builder().workspaceId(workspaceId).notification(notification).build());
    }
}
