package api.m2.movements.unit.services


import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.domain.category.Category
import api.m2.movements.domain.currencies.Currency
import api.m2.movements.domain.movements.Movement

import api.m2.movements.domain.movements.MovementType
import api.m2.movements.shared.exception.PermissionDeniedException
import api.m2.movements.application.category.CategoryMapper
import api.m2.movements.application.currencies.CurrencyMapper
import api.m2.movements.application.movements.MovementMapper
import api.m2.movements.application.movements.MovementMapperImpl
import api.m2.movements.dto.movements.MovementRecord
import api.m2.movements.dto.movements.MovementToAdd
import api.m2.movements.dto.identity.WorkspaceBaseRecord
import api.m2.movements.domain.movements.MovementRepository
import api.m2.movements.domain.category.WorkspaceCategoryRepository
import api.m2.movements.dto.movements.ImportResultRecord
import api.m2.movements.application.movements.MovementAddService
import api.m2.movements.application.movements.MovementDuplicateFilter
import api.m2.movements.application.movements.MovementFactory
import api.m2.movements.application.movements.MovementItemService
import api.m2.movements.application.movements.MovementPersister
import api.m2.movements.application.movements.MovementRecordAssembler
import api.m2.movements.application.identity.UserService
import api.m2.movements.application.identity.WorkspaceQueryService
import org.mapstruct.factory.Mappers
import org.springframework.context.ApplicationEventPublisher
import org.springframework.test.util.ReflectionTestUtils
import spock.lang.Specification

import java.time.LocalDate

class MovementAddServiceTest extends Specification {

    MovementRepository movementRepository = Mock(MovementRepository)
    MovementMapper movementMapper
    MovementFactory movementFactory = Mock(MovementFactory)
    MovementItemService movementItemService = Mock(MovementItemService)
    ApplicationEventPublisher eventPublisher = Mock(ApplicationEventPublisher)
    WorkspaceQueryService workspaceQueryService = Mock(WorkspaceQueryService)
    UserService userService = Mock(UserService)
    MovementDuplicateFilter movementDuplicateFilter = Mock(MovementDuplicateFilter)
    WorkspaceCategoryRepository workspaceCategoryRepository = Mock(WorkspaceCategoryRepository)

    MovementAddService service

    def setup() {
        movementMapper = new MovementMapperImpl()
        ReflectionTestUtils.setField(movementMapper, "categoryMapper", Mappers.getMapper(CategoryMapper))
        ReflectionTestUtils.setField(movementMapper, "currencyMapper", Mappers.getMapper(CurrencyMapper))

        service = new MovementAddService(
                movementRepository,
                movementFactory,
                eventPublisher,
                movementDuplicateFilter,
                new MovementPersister(movementRepository, movementItemService, eventPublisher),
                new MovementRecordAssembler(movementMapper, Mappers.getMapper(CategoryMapper),
                        workspaceCategoryRepository, workspaceQueryService, userService)
        )
        workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(_ as Long) >> []
        workspaceQueryService.findWorkspaceNameById(_ as Long) >> "Familia"
        userService.getUserNamesByIds(_ as List<Long>) >> [:]
        movementItemService.getItems(_ as Long) >> []
    }

    def buildMovement(Long workspaceId) {
        def movement = Movement.builder()
                .id(42L)
                .amount(new BigDecimal("500.00"))
                .description("Supermercado")
                .date(LocalDate.now())
                .type(MovementType.DEBITO)
                .workspaceId(workspaceId)
                .categories([Category.builder().description("HOGAR").build()] as Set)
                .currency(Currency.builder().id(1L).symbol("ARS").build())
                .ownerId(10L)
                .build()
        return movement
    }

    def buildMovementWithCategory(Long workspaceId) {
        def movement = buildMovement(workspaceId)
        movement.categories = [Category.builder().id(7L).description("HOGAR").build()] as Set
        return movement
    }

    def workspaceCategoryFor(Movement movement) {
        return WorkspaceCategory.builder()
                .workspaceId(movement.workspaceId)
                .category(movement.categories.first())
                .iconName("ShoppingCartOutlined")
                .iconColor("#ff0000")
                .build()
    }

    def "saveMovement - should verify membership and save movement"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("500.00"))
                .date(LocalDate.now())
                .description("Supermercado")
                .categories(["HOGAR"])
                .type("GASTO")
                .currency("ARS")
                .build()
        def movement = buildMovement(1L)

        movementFactory.create(_ as MovementToAdd) >> movement

        when:
        service.saveMovement(dto)

        then:
        1 * movementRepository.save(_ as Movement) >> movement
        1 * eventPublisher.publishEvent(_ as MovementRecord)
    }

    def "saveMovement - should return the existing movement and not save again when clientId was already used"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("500.00"))
                .date(LocalDate.now())
                .description("Supermercado")
                .categories(["HOGAR"])
                .type("GASTO")
                .currency("ARS")
                .clientId("client-1")
                .build()
        def existing = buildMovement(1L)
        movementFactory.create(_ as MovementToAdd) >> buildMovement(1L)
        movementRepository.findByWorkspaceIdAndClientId(1L, "client-1") >> Optional.of(existing)

        when:
        def result = service.saveMovement(dto)

        then:
        0 * movementRepository.save(_)
        0 * eventPublisher.publishEvent(_)
        result.id() == 42L
    }

    def "saveMovement - should save normally when clientId is new"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("500.00"))
                .date(LocalDate.now())
                .description("Supermercado")
                .categories(["HOGAR"])
                .type("GASTO")
                .currency("ARS")
                .clientId("client-2")
                .build()
        def movement = buildMovement(1L)
        movementFactory.create(_ as MovementToAdd) >> movement
        movementRepository.findByWorkspaceIdAndClientId(1L, "client-2") >> Optional.empty()

        when:
        service.saveMovement(dto)

        then:
        1 * movementRepository.save(_ as Movement) >> movement
        1 * eventPublisher.publishEvent(_ as MovementRecord)
    }

    def "saveMovement - should publish MovementRecord enriched with workspace and owner metadata"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("500.00"))
                .date(LocalDate.now())
                .description("Supermercado")
                .categories(["HOGAR"])
                .type("GASTO")
                .currency("ARS")
                .build()
        def movement = buildMovement(1L)

        movementFactory.create(_ as MovementToAdd) >> movement
        movementRepository.save(movement) >> movement
        workspaceQueryService.findWorkspaceNameById(1L) >> "Familia"

        when:
        def result = service.saveMovement(dto)

        then:
        1 * userService.getUserNamesByIds([10L]) >> [10L: "Matias"]
        result.metadata().workspace() == WorkspaceBaseRecord.builder().id(1L).name("Familia").build()
        result.metadata().owner().givenName() == "Matias"
        result.metadata().owner().id() == 10L
    }

    def "saveMovement - should publish MovementRecord with the workspace's category icons"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("500.00"))
                .date(LocalDate.now())
                .description("Supermercado")
                .categories(["HOGAR"])
                .type("GASTO")
                .currency("ARS")
                .build()
        def movement = buildMovementWithCategory(1L)
        movementFactory.create(_ as MovementToAdd) >> movement
        movementRepository.save(movement) >> movement

        when:
        def result = service.saveMovement(dto)

        then:
        1 * workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(1L) >> [workspaceCategoryFor(movement)]
        1 * eventPublisher.publishEvent({
            it.categories().first().iconName() == "ShoppingCartOutlined" &&
                    it.categories().first().iconColor() == "#ff0000"
        })
        result.categories().first().iconName() == "ShoppingCartOutlined"
        result.categories().first().isActive()
    }

    def "saveMovement - should fall back to the default icon when the category has no workspace row"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("500.00"))
                .date(LocalDate.now())
                .description("Supermercado")
                .categories(["HOGAR"])
                .type("GASTO")
                .currency("ARS")
                .build()
        def movement = buildMovementWithCategory(1L)
        movementFactory.create(_ as MovementToAdd) >> movement
        movementRepository.save(movement) >> movement

        when:
        def result = service.saveMovement(dto)

        then:
        result.categories().first().iconName() == "QuestionOutlined"
        result.categories().first().iconColor() == "#d9d9d9"
    }

    def "saveMovement - should throw PermissionDeniedException when user is not a member of the workspace"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("500.00"))
                .date(LocalDate.now())
                .description("Supermercado")
                .categories(["HOGAR"])
                .type("GASTO")
                .currency("ARS")
                .build()

        movementFactory.create(_ as MovementToAdd) >> {
            throw new PermissionDeniedException("No tienes permiso para operar sobre este recurso")
        }

        when:
        service.saveMovement(dto)

        then:
        thrown(PermissionDeniedException)
        0 * movementRepository.save(_ as Movement)
    }

    def "saveMovements - should save every movement and return one record per item in order"() {
        given:
        def first = MovementToAdd.builder().amount(new BigDecimal("10.00")).date(LocalDate.now())
                .description("Pan").type("GASTO").currency("ARS").bank("Santander").build()
        def second = MovementToAdd.builder().amount(new BigDecimal("20.00")).date(LocalDate.now())
                .description("Leche").type("GASTO").currency("ARS").bank("Santander").build()
        def savedFirst = buildMovement(1L)
        savedFirst.id = 1L
        def savedSecond = buildMovement(1L)
        savedSecond.id = 2L
        movementFactory.create(first) >> savedFirst
        movementFactory.create(second) >> savedSecond

        when:
        def result = service.saveMovements([first, second])

        then:
        1 * movementRepository.save(savedFirst) >> savedFirst
        1 * movementRepository.save(savedSecond) >> savedSecond
        2 * eventPublisher.publishEvent(_ as MovementRecord)
        result*.id() == [1L, 2L]
    }

    def "saveMovements - should return an empty list and save nothing when the list is empty"() {
        when:
        def result = service.saveMovements([])

        then:
        0 * movementRepository.save(_)
        0 * eventPublisher.publishEvent(_)
        result == []
    }

    def "saveExpenseAll - should save only new movements and report duplicates"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("500.00"))
                .date(LocalDate.now())
                .description("Supermercado")
                .categories([])
                .type("DEBITO")
                .currency("EUR")
                .cuotaActual(0)
                .cuotasTotales(0)
                .bank("SANTANDER")
                .build()
        def existing = buildMovement(1L)
        def fresh = buildMovement(1L)
        movementFactory.create(_ as MovementToAdd) >>> [existing, fresh]
        movementDuplicateFilter.filterNew([existing, fresh], 1L) >> [fresh]

        when:
        def result = service.saveExpenseAll([dto, dto])

        then:
        1 * movementRepository.saveAll({ it.size() == 1 && it[0].is(fresh) }) >> [fresh]
        1 * eventPublisher.publishEvent(_ as MovementRecord)
        result == ImportResultRecord.builder().imported(1).duplicated(1).build()
    }

    def "saveExpenseAll - should load the workspace icons once and publish every record with them"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("500.00"))
                .date(LocalDate.now())
                .description("Supermercado")
                .categories([])
                .type("DEBITO")
                .currency("EUR")
                .cuotaActual(0)
                .cuotasTotales(0)
                .bank("SANTANDER")
                .build()
        def first = buildMovementWithCategory(1L)
        def second = buildMovementWithCategory(1L)
        movementFactory.create(_ as MovementToAdd) >>> [first, second]
        movementDuplicateFilter.filterNew([first, second], 1L) >> [first, second]
        movementRepository.saveAll(_ as List<Movement>) >> [first, second]

        when:
        service.saveExpenseAll([dto, dto])

        then:
        1 * workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(1L) >> [workspaceCategoryFor(first)]
        2 * eventPublisher.publishEvent({
            it.categories().first().iconName() == "ShoppingCartOutlined"
        })
    }

    def "saveExpenseAll - should not save anything when every movement is a duplicate"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("500.00"))
                .date(LocalDate.now())
                .description("Supermercado")
                .categories([])
                .type("DEBITO")
                .currency("EUR")
                .cuotaActual(0)
                .cuotasTotales(0)
                .bank("SANTANDER")
                .build()
        def existing = buildMovement(1L)
        movementFactory.create(_ as MovementToAdd) >> existing
        movementDuplicateFilter.filterNew([existing], 1L) >> []

        when:
        def result = service.saveExpenseAll([dto])

        then:
        0 * movementRepository.saveAll(_ as List<Movement>)
        0 * eventPublisher.publishEvent(_ as MovementRecord)
        result == ImportResultRecord.builder().imported(0).duplicated(1).build()
    }
}
