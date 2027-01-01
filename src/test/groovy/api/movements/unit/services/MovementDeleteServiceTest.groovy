package api.movements.unit.services

import api.movements.domain.category.WorkspaceCategory
import api.movements.dto.identity.UserMe
import api.movements.domain.category.Category
import api.movements.domain.currencies.Currency
import api.movements.domain.movements.Movement

import api.movements.domain.movements.MovementType
import api.movements.shared.exception.EntityNotFoundException
import api.movements.event.movements.MovementDeletedEvent
import api.movements.domain.movements.MovementRepository
import api.movements.application.movements.MovementItemService
import api.movements.application.identity.UserService
import org.springframework.context.ApplicationEventPublisher
import api.movements.application.movements.MovementChangePublisher
import api.movements.application.movements.MovementDeleteService
import api.movements.event.movements.MovementAction
import spock.lang.Specification

import java.time.LocalDate

class MovementDeleteServiceTest extends Specification {

    MovementRepository movementRepository = Mock(MovementRepository)
    MovementItemService movementItemService = Mock(MovementItemService)
    ApplicationEventPublisher eventPublisher = Mock(ApplicationEventPublisher)
    UserService userService = Mock(UserService)
    MovementChangePublisher changePublisher = Mock(MovementChangePublisher)

    MovementDeleteService service

    def setup() {
        service = new MovementDeleteService(
                movementRepository,
                movementItemService,
                eventPublisher,
                userService,
                changePublisher
        )
    }

    def buildMovement(Long workspaceId) {
        def movement = Movement.builder()
                .id(42L)
                .amount(new BigDecimal("500.00"))
                .description("Supermercado")
                .date(LocalDate.now())
                .type(MovementType.DEBITO)
                .workspaceId(workspaceId)
                .categories([WorkspaceCategory.builder().category(Category.builder().description("HOGAR").build()).build()] as Set)
                .currency(Currency.builder().id(1L).symbol("ARS").build())
                .ownerId(10L)
                .build()
        return movement
    }

    def "deleteMovement - should delete and publish event when called"() {
        given:
        def movement = buildMovement(2L)
        movementRepository.findById(20L) >> Optional.of(movement)

        when:
        service.deleteMovement(20L)

        then:
        1 * movementRepository.deleteById(20L)
        1 * eventPublisher.publishEvent(_ as MovementDeletedEvent)
    }

    def "deleteMovement - should publish the deleted movement content before removing it"() {
        given:
        def movement = buildMovement(2L)
        movementRepository.findById(20L) >> Optional.of(movement)

        when:
        service.deleteMovement(20L)

        then:
        1 * changePublisher.publish(MovementAction.DELETED, movement)

        then:
        1 * movementRepository.deleteById(20L)
    }

    def "deleteAllMovementsOfCurrentUser - should publish every deleted movement"() {
        given:
        def first = buildMovement(2L)
        def second = buildMovement(3L)
        userService.getMe() >> UserMe.builder().id(10L).build()
        movementRepository.findAllByOwnerId(10L) >> [first, second]

        when:
        service.deleteAllMovementsOfCurrentUser()

        then:
        1 * changePublisher.publish(MovementAction.DELETED, first)
        1 * changePublisher.publish(MovementAction.DELETED, second)
    }

    def "deleteMovement - should throw EntityNotFoundException when movement does not exist"() {
        given:
        movementRepository.findById(999L) >> Optional.empty()

        when:
        service.deleteMovement(999L)

        then:
        thrown(EntityNotFoundException)
        0 * movementRepository.deleteById(_ as Long)
    }

    def "deleteAllMovementsOfCurrentUser - should delete only the caller's movements and publish one event each"() {
        given:
        userService.getMe() >> UserMe.builder().id(5L).build()
        def first = Movement.builder().id(1L).workspaceId(2L).ownerId(5L).build()
        def second = Movement.builder().id(2L).workspaceId(3L).ownerId(5L).build()
        movementRepository.findAllByOwnerId(5L) >> [first, second]

        when:
        def deleted = service.deleteAllMovementsOfCurrentUser()

        then:
        deleted == 2
        1 * movementItemService.deleteItemsOf([1L, 2L])
        1 * movementRepository.deleteAll([first, second])
        1 * eventPublisher.publishEvent(MovementDeletedEvent.builder().movementId(1L).workspaceId(2L).build())
        1 * eventPublisher.publishEvent(MovementDeletedEvent.builder().movementId(2L).workspaceId(3L).build())
    }

    def "deleteAllMovementsOfCurrentUser - should do nothing when the caller has no movements"() {
        given:
        userService.getMe() >> UserMe.builder().id(5L).build()
        movementRepository.findAllByOwnerId(5L) >> []

        when:
        def deleted = service.deleteAllMovementsOfCurrentUser()

        then:
        deleted == 0
        0 * movementRepository.deleteAll(_)
        0 * eventPublisher.publishEvent(_)
    }
}
