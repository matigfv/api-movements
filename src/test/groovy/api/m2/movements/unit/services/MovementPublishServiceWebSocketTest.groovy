package api.m2.movements.unit.services

import api.m2.movements.shared.websocket.EventType
import api.m2.movements.event.movements.MovementDeletedEvent
import api.m2.movements.dto.movements.MovementRecord
import api.m2.movements.dto.identity.WorkspaceBaseRecord
import api.m2.movements.infrastructure.movements.MovementPublishServiceWebSocket
import org.springframework.messaging.simp.SimpMessagingTemplate
import spock.lang.Specification

class MovementPublishServiceWebSocketTest extends Specification {

    SimpMessagingTemplate messagingTemplate = Mock(SimpMessagingTemplate)
    MovementPublishServiceWebSocket service

    def setup() {
        service = new MovementPublishServiceWebSocket(messagingTemplate)
    }

    def "publishMovementAdded - should publish to correct topic with MOVEMENT_ADDED event"() {
        given:
        def metadata = MovementRecord.Metadata.builder()
                .workspace(WorkspaceBaseRecord.builder().id(1L).name("Familia").build())
                .build()
        def movementRecord = MovementRecord.builder().id(1L).metadata(metadata).items([]).build()

        when:
        service.publishMovementAdded(movementRecord)

        then:
        1 * messagingTemplate.convertAndSend("/topic/movimientos/1/new", _)
    }

    def "publishDeleteOfMovement - should publish to correct topic with MOVEMENT_DELETED event"() {
        given:
        def event = MovementDeletedEvent.builder().movementId(42L).workspaceId(1L).build()

        when:
        service.publishDeleteOfMovement(event)

        then:
        1 * messagingTemplate.convertAndSend("/topic/movimientos/1/delete", _)
    }

    def "publishMovementAdded - should publish EventWrapper with correct eventType"() {
        given:
        def metadata = MovementRecord.Metadata.builder()
                .workspace(WorkspaceBaseRecord.builder().id(5L).name("Familia").build())
                .build()
        def movementRecord = MovementRecord.builder().id(1L).metadata(metadata).items([]).build()

        when:
        service.publishMovementAdded(movementRecord)

        then:
        1 * messagingTemplate.convertAndSend(_, { wrapper ->
            wrapper.eventType() == EventType.MOVEMENT_ADDED &&
            wrapper.message() == movementRecord
        })
    }

    def "publishDeleteOfMovement - should publish EventWrapper with correct eventType and movementId"() {
        given:
        def event = MovementDeletedEvent.builder().movementId(99L).workspaceId(3L).build()

        when:
        service.publishDeleteOfMovement(event)

        then:
        1 * messagingTemplate.convertAndSend(_, { wrapper ->
            wrapper.eventType() == EventType.MOVEMENT_DELETED &&
            wrapper.message() == 99L
        })
    }
}
