package api.m2.movements.unit.services

import api.m2.movements.shared.websocket.EventType
import api.m2.movements.domain.identity.InvitationStatus
import api.m2.movements.domain.identity.WorkspaceRole
import api.m2.movements.event.identity.InvitationAcceptedReceivedEvent
import api.m2.movements.event.identity.InvitationReceivedEvent
import api.m2.movements.infrastructure.identity.InvitationPublishServiceWebSocket
import org.springframework.messaging.simp.SimpMessagingTemplate
import spock.lang.Specification

import java.time.LocalDateTime

class InvitationPublishServiceWebSocketTest extends Specification {

    SimpMessagingTemplate messagingTemplate = Mock(SimpMessagingTemplate)
    InvitationPublishServiceWebSocket service

    def setup() {
        service = new InvitationPublishServiceWebSocket(messagingTemplate)
    }

    def "onInvitationReceived - publishes to the invited user's email-scoped topic"() {
        given:
        def event = InvitationReceivedEvent.builder()
                .invitationId(1L)
                .workspaceId(10L)
                .workspaceName("Casa")
                .invitedByEmail("owner@example.com")
                .invitedUserEmail("invited@example.com")
                .role(WorkspaceRole.COLLABORATOR)
                .createdAt(LocalDateTime.now())
                .build()

        when:
        service.onInvitationReceived(event)

        then:
        1 * messagingTemplate.convertAndSend("/topic/invitations/invited@example.com/new", _)
    }

    def "onInvitationReceived - wraps a WorkspaceInvitationDTO (matching the REST shape) with INVITATION_ADDED eventType"() {
        given:
        def createdAt = LocalDateTime.now()
        def event = InvitationReceivedEvent.builder()
                .invitationId(2L)
                .workspaceId(11L)
                .workspaceName("Oficina")
                .invitedByEmail("boss@example.com")
                .invitedUserEmail("worker@example.com")
                .role(WorkspaceRole.READ_ONLY)
                .createdAt(createdAt)
                .build()

        when:
        service.onInvitationReceived(event)

        then:
        1 * messagingTemplate.convertAndSend(_, { wrapper ->
            wrapper.eventType() == EventType.INVITATION_ADDED &&
            wrapper.message().id() == event.invitationId() &&
            wrapper.message().workspaceId() == event.workspaceId() &&
            wrapper.message().workspaceName() == event.workspaceName() &&
            wrapper.message().invitedByEmail() == event.invitedByEmail() &&
            wrapper.message().status() == InvitationStatus.PENDING &&
            wrapper.message().role() == WorkspaceRole.READ_ONLY &&
            wrapper.message().createdAt() == createdAt
        })
    }

    def "onInvitationAccepted - publishes to the workspace's members topic"() {
        given:
        def event = InvitationAcceptedReceivedEvent.builder()
                .invitationId(1L)
                .workspaceId(10L)
                .workspaceName("Casa")
                .acceptedByEmail("invited@example.com")
                .acceptedAt(LocalDateTime.now())
                .build()

        when:
        service.onInvitationAccepted(event)

        then:
        1 * messagingTemplate.convertAndSend("/topic/workspace/10/members/update", _)
    }

    def "onInvitationAccepted - wraps the event with MEMBERSHIP_UPDATED eventType"() {
        given:
        def event = InvitationAcceptedReceivedEvent.builder()
                .invitationId(2L)
                .workspaceId(11L)
                .workspaceName("Oficina")
                .acceptedByEmail("worker@example.com")
                .acceptedAt(LocalDateTime.now())
                .build()

        when:
        service.onInvitationAccepted(event)

        then:
        1 * messagingTemplate.convertAndSend(_, { wrapper ->
            wrapper.eventType() == EventType.MEMBERSHIP_UPDATED &&
            wrapper.message() == event
        })
    }
}
