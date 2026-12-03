package api.m2.movements.unit.services

import api.m2.movements.application.category.WorkspaceCategoryMapper
import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.domain.category.Category
import api.m2.movements.domain.currencies.Currency
import api.m2.movements.domain.movements.Movement

import api.m2.movements.domain.movements.MovementType
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.application.currencies.CurrencyMapper
import api.m2.movements.application.movements.MovementMapper
import api.m2.movements.application.movements.MovementMapperImpl
import api.m2.movements.event.category.CategoryCorrectedEvent
import api.m2.movements.dto.category.CategoryUpdateRecord
import api.m2.movements.dto.movements.MovementToUpdate
import api.m2.movements.domain.movements.MovementRepository
import api.m2.movements.application.movements.MovementFactory
import api.m2.movements.application.movements.MovementItemService
import org.mapstruct.factory.Mappers
import org.springframework.context.ApplicationEventPublisher
import org.springframework.test.util.ReflectionTestUtils
import api.m2.movements.application.movements.MovementUpdateService
import spock.lang.Specification

import java.time.LocalDate

class MovementUpdateServiceTest extends Specification {

    MovementRepository movementRepository = Mock(MovementRepository)
    MovementMapper movementMapper
    MovementFactory movementFactory = Mock(MovementFactory)
    MovementItemService movementItemService = Mock(MovementItemService)
    ApplicationEventPublisher eventPublisher = Mock(ApplicationEventPublisher)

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
                eventPublisher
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

    def "updateMovement - should publish a category correction when the category changed"() {
        given:
        def dto = MovementToUpdate.builder()
                .categories([CategoryUpdateRecord.builder().description("SUPERMERCADO").build()])
                .build()
        def movement = buildMovement(1L)
        movement.categories = [WorkspaceCategory.builder().id(1L).category(Category.builder().id(1L).description("SIN CATEGORIA").build()).build()] as Set
        movementRepository.findById(10L) >> Optional.of(movement)
        movementFactory.applyUpdates(dto, movement) >> {
            movement.categories = [WorkspaceCategory.builder().id(5L).category(Category.builder().id(5L).description("SUPERMERCADO").build()).build()] as Set
        }

        when:
        service.updateMovement(dto, 10L)

        then:
        1 * eventPublisher.publishEvent(_ as CategoryCorrectedEvent) >> { List args ->
            def event = args[0] as CategoryCorrectedEvent
            assert event.workspaceId() == 1L
            assert event.movementDescription() == "Supermercado"
            assert event.categoryId() == 5L
        }
    }

    def "updateMovement - should not publish a category correction when categories did not change"() {
        given:
        def dto = MovementToUpdate.builder()
                .categories([CategoryUpdateRecord.builder().description("HOGAR").build()])
                .build()
        def movement = buildMovement(1L)
        movement.categories = [WorkspaceCategory.builder().id(2L).category(Category.builder().id(2L).description("HOGAR").build()).build()] as Set
        movementRepository.findById(10L) >> Optional.of(movement)
        movementFactory.applyUpdates(dto, movement) >> {
            movement.categories = [WorkspaceCategory.builder().id(2L).category(Category.builder().id(2L).description("HOGAR").build()).build()] as Set
        }

        when:
        service.updateMovement(dto, 10L)

        then:
        0 * eventPublisher.publishEvent(_ as CategoryCorrectedEvent)
    }

    def "updateMovement - should not publish a category correction when the movement ends with several categories"() {
        given:
        def dto = MovementToUpdate.builder()
                .categories([CategoryUpdateRecord.builder().description("HOGAR").build(), CategoryUpdateRecord.builder().description("SALUD").build()])
                .build()
        def movement = buildMovement(1L)
        movement.categories = [WorkspaceCategory.builder().id(1L).category(Category.builder().id(1L).description("SIN CATEGORIA").build()).build()] as Set
        movementRepository.findById(10L) >> Optional.of(movement)
        movementFactory.applyUpdates(dto, movement) >> {
            movement.categories = [WorkspaceCategory.builder().id(2L).category(Category.builder().id(2L).description("HOGAR").build()).build(),
                                   WorkspaceCategory.builder().id(3L).category(Category.builder().id(3L).description("SALUD").build()).build()] as Set
        }

        when:
        service.updateMovement(dto, 10L)

        then:
        0 * eventPublisher.publishEvent(_ as CategoryCorrectedEvent)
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
