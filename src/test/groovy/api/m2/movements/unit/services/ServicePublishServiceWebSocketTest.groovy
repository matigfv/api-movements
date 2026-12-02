package api.m2.movements.unit.services

import api.m2.movements.shared.websocket.EventType
import api.m2.movements.event.subscriptions.ServiceAddedEvent
import api.m2.movements.event.subscriptions.ServiceDeletedEvent
import api.m2.movements.event.subscriptions.ServicePaidEvent
import api.m2.movements.event.subscriptions.ServiceUpdatedEvent
import api.m2.movements.dto.subscriptions.SubscriptionRecord
import api.m2.movements.infrastructure.subscriptions.ServicePublishServiceWebSocket
import org.springframework.messaging.simp.SimpMessagingTemplate
import spock.lang.Specification

class ServicePublishServiceWebSocketTest extends Specification {

    SimpMessagingTemplate messagingTemplate = Mock(SimpMessagingTemplate)
    ServicePublishServiceWebSocket service

    def setup() {
        service = new ServicePublishServiceWebSocket(messagingTemplate)
    }

    def "publishServicePaid - should publish to update topic with SERVICE_PAID event"() {
        given:
        def subscription = Stub(SubscriptionRecord) {
            workspaceId() >> 1L
        }

        when:
        service.publishServicePaid(ServicePaidEvent.builder().subscription(subscription).build())

        then:
        1 * messagingTemplate.convertAndSend("/topic/servicios/1/update", { wrapper ->
            wrapper.eventType() == EventType.SERVICE_PAID
        })
    }

    def "publishUpdateService - should publish to update topic with SERVICE_UPDATED event"() {
        given:
        def subscription = Stub(SubscriptionRecord) {
            workspaceId() >> 2L
        }

        when:
        service.publishUpdateService(ServiceUpdatedEvent.builder().subscription(subscription).build())

        then:
        1 * messagingTemplate.convertAndSend("/topic/servicios/2/update", { wrapper ->
            wrapper.eventType() == EventType.SERVICE_UPDATED
        })
    }

    def "publishNewService - should publish to new topic with SERVICE_PAID event"() {
        given:
        def subscription = Stub(SubscriptionRecord) {
            workspaceId() >> 3L
        }

        when:
        service.publishNewService(ServiceAddedEvent.builder().subscription(subscription).build())

        then:
        1 * messagingTemplate.convertAndSend("/topic/servicios/3/new", { wrapper ->
            wrapper.eventType() == EventType.SERVICE_PAID
        })
    }

    def "publishDeleteService - should publish to remove topic with SERVICE_DELETED event"() {
        given:
        def subscription = Stub(SubscriptionRecord) {
            workspaceId() >> 4L
        }

        when:
        service.publishDeleteService(ServiceDeletedEvent.builder().subscription(subscription).build())

        then:
        1 * messagingTemplate.convertAndSend("/topic/servicios/4/remove", { wrapper ->
            wrapper.eventType() == EventType.SERVICE_DELETED
        })
    }
}
