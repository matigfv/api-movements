package api.m2.movements.unit.services

import api.m2.movements.enums.EventType
import api.m2.movements.events.MemberRemovedReceivedEvent
import api.m2.movements.services.publishing.websockets.WorkspaceMembershipPublishServiceWebSocket
import api.m2.movements.services.workspaces.IdentityCacheInvalidator
import org.springframework.messaging.simp.SimpMessagingTemplate
import spock.lang.Specification

import java.time.LocalDateTime

class WorkspaceMembershipPublishServiceWebSocketTest extends Specification {

    SimpMessagingTemplate messagingTemplate = Mock(SimpMessagingTemplate)
    IdentityCacheInvalidator identityCacheInvalidator = Mock(IdentityCacheInvalidator)
    WorkspaceMembershipPublishServiceWebSocket service

    def setup() {
        service = new WorkspaceMembershipPublishServiceWebSocket(messagingTemplate, identityCacheInvalidator)
    }

    def "onMemberRemoved - invalidates the cached authorization before notifying the removed user"() {
        given:
        def event = MemberRemovedReceivedEvent.builder()
                .workspaceId(10L)
                .workspaceName("Casa")
                .removedByEmail("owner@example.com")
                .removedUserEmail("removed@example.com")
                .removedAt(LocalDateTime.now())
                .build()

        when:
        service.onMemberRemoved(event)

        then:
        1 * identityCacheInvalidator.invalidateAuthorization()

        then:
        1 * messagingTemplate.convertAndSend("/topic/membership/removed@example.com/remove", _)
    }

    def "onMemberRemoved - publishes to the removed user's email-scoped topic"() {
        given:
        def event = MemberRemovedReceivedEvent.builder()
                .workspaceId(10L)
                .workspaceName("Casa")
                .removedByEmail("owner@example.com")
                .removedUserEmail("removed@example.com")
                .removedAt(LocalDateTime.now())
                .build()

        when:
        service.onMemberRemoved(event)

        then:
        1 * messagingTemplate.convertAndSend("/topic/membership/removed@example.com/remove", _)
    }

    def "onMemberRemoved - wraps the event with WORKSPACE_LEFT eventType"() {
        given:
        def event = MemberRemovedReceivedEvent.builder()
                .workspaceId(11L)
                .workspaceName("Oficina")
                .removedByEmail("boss@example.com")
                .removedUserEmail("worker@example.com")
                .removedAt(LocalDateTime.now())
                .build()

        when:
        service.onMemberRemoved(event)

        then:
        1 * messagingTemplate.convertAndSend(_, { wrapper ->
            wrapper.eventType() == EventType.WORKSPACE_LEFT &&
            wrapper.message() == event
        })
    }
}
