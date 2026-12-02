package api.m2.movements.unit.services

import api.m2.movements.shared.websocket.EventType
import api.m2.movements.domain.notifications.NotificationSeverity
import api.m2.movements.event.notifications.NotificationEvent
import api.m2.movements.dto.notifications.NotificationRecord
import api.m2.movements.infrastructure.notifications.NotificationPublishServiceWebSocket
import org.springframework.messaging.simp.SimpMessagingTemplate
import spock.lang.Specification

import java.time.LocalDateTime

class NotificationPublishServiceWebSocketTest extends Specification {

    SimpMessagingTemplate messagingTemplate = Mock(SimpMessagingTemplate)
    NotificationPublishServiceWebSocket service

    def setup() {
        service = new NotificationPublishServiceWebSocket(messagingTemplate)
    }

    def "publishNotification - should publish to the workspace notifications topic"() {
        given:
        def notification = NotificationRecord.builder()
                .id("abc-123")
                .title("Presupuesto superado")
                .message("Comida — \$45000/\$40000")
                .severity(NotificationSeverity.WARNING)
                .createdAt(LocalDateTime.now())
                .build()
        def event = NotificationEvent.builder().workspaceId(4L).notification(notification).build()

        when:
        service.publishNotification(event)

        then:
        1 * messagingTemplate.convertAndSend("/topic/notifications/4/new", _)
    }

    def "publishNotification - should wrap the notification with NOTIFICATION_NEW eventType"() {
        given:
        def notification = NotificationRecord.builder()
                .id("abc-123")
                .title("Servicio pagado")
                .message("Netflix — \$10.00")
                .severity(NotificationSeverity.SUCCESS)
                .createdAt(LocalDateTime.now())
                .build()
        def event = NotificationEvent.builder().workspaceId(9L).notification(notification).build()

        when:
        service.publishNotification(event)

        then:
        1 * messagingTemplate.convertAndSend(_, { wrapper ->
            wrapper.eventType() == EventType.NOTIFICATION_NEW &&
            wrapper.message() == notification
        })
    }
}
