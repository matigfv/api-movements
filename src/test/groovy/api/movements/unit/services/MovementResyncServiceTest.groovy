package api.movements.unit.services

import api.movements.application.movements.MovementChangePublisher
import api.movements.application.movements.MovementResyncService
import api.movements.domain.movements.Movement
import api.movements.domain.movements.MovementRepository
import api.movements.event.movements.MovementAction
import org.springframework.transaction.support.TransactionCallback
import org.springframework.transaction.support.TransactionTemplate
import spock.lang.Specification

class MovementResyncServiceTest extends Specification {

    MovementRepository movementRepository = Mock(MovementRepository)
    MovementChangePublisher changePublisher = Mock(MovementChangePublisher)
    TransactionTemplate transactionTemplate = Mock(TransactionTemplate)

    MovementResyncService service = new MovementResyncService(movementRepository, changePublisher, transactionTemplate)

    def setup() {
        transactionTemplate.execute(_ as TransactionCallback) >> { List args -> (args[0] as TransactionCallback).doInTransaction(null) }
    }

    def "resyncAll - should publish every movement as updated, page by page, and return the total"() {
        given:
        def first = Movement.builder().id(1L).build()
        def second = Movement.builder().id(2L).build()
        def third = Movement.builder().id(3L).build()
        movementRepository.findNextPage(0L, MovementResyncService.PAGE_SIZE) >> [first, second]
        movementRepository.findNextPage(2L, MovementResyncService.PAGE_SIZE) >> [third]
        movementRepository.findNextPage(3L, MovementResyncService.PAGE_SIZE) >> []

        when:
        def total = service.resyncAll()

        then:
        total == 3
        1 * changePublisher.publish(MovementAction.UPDATED, first)
        1 * changePublisher.publish(MovementAction.UPDATED, second)
        1 * changePublisher.publish(MovementAction.UPDATED, third)
    }

    def "resyncAll - should return zero and publish nothing when there are no movements"() {
        given:
        movementRepository.findNextPage(0L, MovementResyncService.PAGE_SIZE) >> []

        when:
        def total = service.resyncAll()

        then:
        total == 0
        0 * changePublisher.publish(*_)
    }
}
