package api.m2.movements.unit.services

import api.m2.movements.shared.websocket.EventType
import api.m2.movements.dto.category.CategoryRecord
import api.m2.movements.event.category.CategoryUpdatedEvent
import api.m2.movements.infrastructure.category.CategoryPublishServiceWebSocket
import org.springframework.messaging.simp.SimpMessagingTemplate
import spock.lang.Specification

class CategoryPublishServiceWebSocketTest extends Specification {

    SimpMessagingTemplate messagingTemplate = Mock(SimpMessagingTemplate)
    CategoryPublishServiceWebSocket service

    def setup() {
        service = new CategoryPublishServiceWebSocket(messagingTemplate)
    }

    def "publishCategoryUpdated - should publish to correct topic with CATEGORY_UPDATED event"() {
        given:
        def category = Stub(CategoryRecord)
        def event = CategoryUpdatedEvent.builder().category(category).workspaceId(1L).build()

        when:
        service.publishCategoryUpdated(event)

        then:
        1 * messagingTemplate.convertAndSend("/topic/categories/1/update", { wrapper ->
            wrapper.eventType() == EventType.CATEGORY_UPDATED &&
            wrapper.message() == category
        })
    }

    def "publishCategoryUpdated - should use workspaceId from event"() {
        given:
        def category = Stub(CategoryRecord)
        def event = CategoryUpdatedEvent.builder().category(category).workspaceId(42L).build()

        when:
        service.publishCategoryUpdated(event)

        then:
        1 * messagingTemplate.convertAndSend("/topic/categories/42/update", _)
    }
}
