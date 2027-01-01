package api.movements.unit.services

import api.movements.application.movements.MovementChangePublisher
import api.movements.application.movements.MovementItemService
import api.movements.application.movements.MovementRecordAssembler
import api.movements.domain.movements.Movement
import api.movements.domain.movements.MovementType
import api.movements.dto.movements.MovementRecord
import api.movements.event.movements.MovementAction
import api.movements.event.movements.MovementChangedEvent
import org.springframework.context.ApplicationEventPublisher
import spock.lang.Specification

import java.time.LocalDate

class MovementChangePublisherTest extends Specification {

    MovementRecordAssembler assembler = Mock(MovementRecordAssembler)
    MovementItemService movementItemService = Mock(MovementItemService)
    ApplicationEventPublisher eventPublisher = Mock(ApplicationEventPublisher)

    MovementChangePublisher publisher = new MovementChangePublisher(assembler, movementItemService, eventPublisher)

    def "publish - should emit the assembled movement with its action, without resolving identity"() {
        given:
        def movement = Movement.builder().id(42L).workspaceId(2L).ownerId(10L).type(MovementType.DEBITO)
                .date(LocalDate.now()).description("Ikea").amount(BigDecimal.TEN).build()
        def context = MovementRecordAssembler.Context.builder().build()
        def record = MovementRecord.builder().id(42L).description("Ikea").build()
        assembler.contextWithoutIdentity(2L) >> context
        movementItemService.getItems(42L) >> []
        assembler.assemble(movement, context, []) >> record

        when:
        publisher.publish(MovementAction.UPDATED, movement)

        then:
        1 * eventPublisher.publishEvent({ MovementChangedEvent event ->
            event.action() == MovementAction.UPDATED && event.movement() == record
        })
        0 * assembler.contextFor(*_)
    }

    def "routingKey - should be movement.<action> in lower case"() {
        expect:
        MovementAction.CREATED.routingKey() == "movement.created"
        MovementAction.UPDATED.routingKey() == "movement.updated"
        MovementAction.DELETED.routingKey() == "movement.deleted"
    }
}
