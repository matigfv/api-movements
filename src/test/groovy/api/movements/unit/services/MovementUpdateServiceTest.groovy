package api.movements.unit.services

import api.movements.application.category.WorkspaceCategoryMapper
import api.movements.domain.category.WorkspaceCategory
import api.movements.domain.category.Category
import api.movements.domain.currencies.Currency
import api.movements.domain.movements.Movement

import api.movements.domain.movements.MovementType
import api.movements.shared.exception.EntityNotFoundException
import api.movements.application.currencies.CurrencyMapper
import api.movements.application.movements.MovementMapper
import api.movements.application.movements.MovementMapperImpl
import api.movements.dto.category.CategoryUpdateRecord
import api.movements.dto.movements.MovementToUpdate
import api.movements.domain.movements.MovementRepository
import api.movements.application.movements.MovementFactory
import api.movements.application.movements.MovementItemService
import org.mapstruct.factory.Mappers
import org.springframework.test.util.ReflectionTestUtils
import api.movements.application.movements.MovementChangePublisher
import api.movements.application.movements.MovementUpdateService
import api.movements.event.movements.MovementAction
import spock.lang.Specification

import java.time.LocalDate

class MovementUpdateServiceTest extends Specification {

    MovementRepository movementRepository = Mock(MovementRepository)
    MovementMapper movementMapper
    MovementFactory movementFactory = Mock(MovementFactory)
    MovementItemService movementItemService = Mock(MovementItemService)
    MovementChangePublisher changePublisher = Mock(MovementChangePublisher)

    MovementUpdateService service

    def setup() {
        movementMapper = new MovementMapperImpl()
        ReflectionTestUtils.setField(movementMapper, "workspaceCategoryMapper", Mappers.getMapper(WorkspaceCategoryMapper))
        ReflectionTestUtils.setField(movementMapper, "currencyMapper", Mappers.getMapper(CurrencyMapper))

        service = new MovementUpdateService(
                movementRepository,
                movementMapper,
                movementFactory,
                movementItemService,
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

    def "updateMovement - should update movement when called"() {
        given:
        def dto = MovementToUpdate.builder().build()
        def movement = buildMovement(1L)
        movementRepository.findById(10L) >> Optional.of(movement)

        when:
        service.updateMovement(dto, 10L)

        then:
        1 * movementRepository.save(_ as Movement)
    }

    def "updateMovement - should flush and publish the updated movement"() {
        given:
        def dto = MovementToUpdate.builder().build()
        def movement = buildMovement(1L)
        movementRepository.findById(10L) >> Optional.of(movement)

        when:
        service.updateMovement(dto, 10L)

        then:
        1 * movementRepository.save(movement)

        then:
        1 * movementRepository.flush()

        then:
        1 * changePublisher.publish(MovementAction.UPDATED, movement)
    }

    def "updateMovement - should throw EntityNotFoundException when movement does not exist"() {
        given:
        def dto = MovementToUpdate.builder().build()
        movementRepository.findById(999L) >> Optional.empty()

        when:
        service.updateMovement(dto, 999L)

        then:
        thrown(EntityNotFoundException)
        0 * movementRepository.save(_ as Movement)
    }

    def "updateMovement mapper - should not touch type when not provided"() {
        given:
        def dto = MovementToUpdate.builder().build()
        def movement = Movement.builder().build()
        movement.setType(MovementType.DEBITO)

        when:
        movementMapper.updateMovement(dto, movement)

        then:
        movement.type == MovementType.DEBITO
    }

    def "updateMovement mapper - should change type between non-CREDITO types without touching cuotas"() {
        given:
        def dto = MovementToUpdate.builder().type("INGRESO").build()
        def movement = Movement.builder().build()
        movement.setType(MovementType.DEBITO)

        when:
        movementMapper.updateMovement(dto, movement)

        then:
        movement.type == MovementType.INGRESO
        movement.cuotaActual == null
        movement.cuotasTotales == null
        movement.lastCreditPayment == null
    }

    def "updateMovement mapper - moving out of CREDITO clears cuotaActual, cuotasTotales and lastCreditPayment"() {
        given:
        def dto = MovementToUpdate.builder().type("DEBITO").build()
        def movement = Movement.builder().build()
        movement.setType(MovementType.CREDITO)
        movement.setCuotaActual(2)
        movement.setCuotasTotales(6)
        movement.setLastCreditPayment(LocalDate.of(2026, 6, 1))

        when:
        movementMapper.updateMovement(dto, movement)

        then:
        movement.type == MovementType.DEBITO
        movement.cuotaActual == null
        movement.cuotasTotales == null
        movement.lastCreditPayment == null
    }

    def "updateMovement mapper - moving into CREDITO paints cuotaActual/cuotasTotales from dto and leaves lastCreditPayment untouched"() {
        given:
        def dto = MovementToUpdate.builder().cuotaActual(2).cuotasTotales(6).type("CREDITO").build()
        def movement = Movement.builder().build()
        movement.setType(MovementType.DEBITO)
        movement.setLastCreditPayment(LocalDate.of(2099, 1, 1))

        when:
        movementMapper.updateMovement(dto, movement)

        then:
        movement.type == MovementType.CREDITO
        movement.cuotaActual == 2
        movement.cuotasTotales == 6
        movement.lastCreditPayment == LocalDate.of(2099, 1, 1)
    }

    def "updateMovement mapper - nulls cuotaActual/cuotasTotales when dto sends them null even without a type change"() {
        given:
        def dto = MovementToUpdate.builder().build()
        def movement = Movement.builder().build()
        movement.setType(MovementType.CREDITO)
        movement.setCuotaActual(2)
        movement.setCuotasTotales(6)
        movement.setLastCreditPayment(LocalDate.of(2026, 6, 1))

        when:
        movementMapper.updateMovement(dto, movement)

        then:
        movement.type == MovementType.CREDITO
        movement.cuotaActual == null
        movement.cuotasTotales == null
        movement.lastCreditPayment == LocalDate.of(2026, 6, 1)
    }
}
