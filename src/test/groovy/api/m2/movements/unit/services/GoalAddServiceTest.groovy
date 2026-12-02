package api.m2.movements.unit.services

import api.m2.movements.domain.goals.Goal
import api.m2.movements.domain.currencies.Currency
import api.m2.movements.domain.notifications.NotificationSeverity
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.application.goals.GoalMapper
import api.m2.movements.dto.goals.GoalContribution
import api.m2.movements.dto.goals.GoalRecord
import api.m2.movements.dto.goals.GoalToAdd
import api.m2.movements.dto.goals.GoalToUpdate
import api.m2.movements.infrastructure.currencies.CurrencyRepository
import api.m2.movements.infrastructure.goals.GoalRepository
import api.m2.movements.application.currencies.WorkspaceCurrencyService
import api.m2.movements.application.goals.GoalAddService
import api.m2.movements.application.notifications.NotificationService
import api.m2.movements.application.identity.WorkspaceQueryService
import spock.lang.Specification

import java.time.LocalDate

class GoalAddServiceTest extends Specification {

    GoalRepository goalRepository = Mock()
    GoalMapper goalMapper = Mock()
    CurrencyRepository currencyRepository = Mock()
    WorkspaceCurrencyService workspaceCurrencyService = Mock()
    WorkspaceQueryService workspaceQueryService = Mock()
    NotificationService notificationService = Mock()

    GoalAddService service

    def setup() {
        service = new GoalAddService(
                goalRepository,
                goalMapper,
                currencyRepository,
                workspaceCurrencyService,
                workspaceQueryService,
                notificationService
        )
    }

    def "save - should verify write access, zero out currentAmount and persist the goal"() {
        given:
        def dto = GoalToAdd.builder()
                .workspaceId(5L)
                .name("Viaje a Bariloche")
                .targetAmount(new BigDecimal("500000.00"))
                .currency("ARS")
                .build()
        def currency = Stub(Currency) { getSymbol() >> "ARS" }
        def goal = Goal.builder().currency(currency).build()
        def savedGoal = Goal.builder().id(1L).workspaceId(5L).currency(currency).build()
        def record = GoalRecord.builder()
                .id(1L)
                .workspaceId(5L)
                .name("Viaje a Bariloche")
                .targetAmount(new BigDecimal("500000.00"))
                .currentAmount(BigDecimal.ZERO)
                .progressPercent(BigDecimal.ZERO)
                .build()

        goalMapper.toEntity(dto, currencyRepository) >> goal
        goalRepository.save(goal) >> savedGoal
        goalMapper.toRecord(savedGoal) >> record

        when:
        def result = service.save(dto)

        then:
        1 * workspaceQueryService.verifyCanWrite(5L)
        1 * workspaceCurrencyService.ensureCurrencyInWorkspace(5L, currency)
        goal.workspaceId == 5L
        goal.currentAmount == BigDecimal.ZERO
        result == record
    }

    def "update - should update only the provided fields"() {
        given:
        def currency = Stub(Currency) { getSymbol() >> "ARS" }
        def goal = Goal.builder()
                .id(10L)
                .workspaceId(5L)
                .name("Old")
                .currency(currency)
                .targetAmount(new BigDecimal("1000.00"))
                .build()
        def dto = GoalToUpdate.builder()
                .name("New name")
                .targetAmount(new BigDecimal("2000.00"))
                .targetDate(LocalDate.of(2027, 1, 1))
                .build()

        goalRepository.findById(10L) >> Optional.of(goal)
        goalMapper.toRecord(goal) >> GoalRecord.builder()
                .id(10L)
                .workspaceId(5L)
                .name("New name")
                .targetAmount(new BigDecimal("2000.00"))
                .currentAmount(BigDecimal.ZERO)
                .targetDate(LocalDate.of(2027, 1, 1))
                .progressPercent(BigDecimal.ZERO)
                .build()

        when:
        service.update(dto, 10L)

        then:
        1 * goalRepository.save(goal)
        goal.name == "New name"
        goal.targetAmount == new BigDecimal("2000.00")
        goal.targetDate == LocalDate.of(2027, 1, 1)
    }

    def "update - should throw EntityNotFoundException when goal does not exist"() {
        given:
        goalRepository.findById(999L) >> Optional.empty()

        when:
        service.update(GoalToUpdate.builder().name("x").build(), 999L)

        then:
        thrown(EntityNotFoundException)
        0 * goalRepository.save(_ as Goal)
    }

    def "update - clears targetDate when the dto explicitly sends null"() {
        given:
        def currency = Stub(Currency) { getSymbol() >> "ARS" }
        def goal = Goal.builder()
                .id(10L)
                .workspaceId(5L)
                .name("Viaje")
                .currency(currency)
                .targetAmount(new BigDecimal("1000.00"))
                .targetDate(LocalDate.of(2027, 1, 1))
                .build()
        def dto = GoalToUpdate.builder().build()

        goalRepository.findById(10L) >> Optional.of(goal)
        goalMapper.toRecord(goal) >> GoalRecord.builder()
                .id(10L)
                .workspaceId(5L)
                .name("Viaje")
                .targetAmount(new BigDecimal("1000.00"))
                .currentAmount(BigDecimal.ZERO)
                .progressPercent(BigDecimal.ZERO)
                .build()

        when:
        service.update(dto, 10L)

        then:
        1 * goalRepository.save(goal)
        goal.name == "Viaje"
        goal.targetAmount == new BigDecimal("1000.00")
        goal.targetDate == null
    }

    def "contribute - should increment currentAmount by the given amount"() {
        given:
        def currency = Stub(Currency) { getSymbol() >> "ARS" }
        def goal = Goal.builder()
                .id(10L)
                .workspaceId(5L)
                .currency(currency)
                .currentAmount(new BigDecimal("100.00"))
                .targetAmount(new BigDecimal("500.00"))
                .build()
        def dto = GoalContribution.builder().amount(new BigDecimal("50.00")).build()

        goalRepository.findById(10L) >> Optional.of(goal)
        goalMapper.toRecord(goal) >> GoalRecord.builder()
                .id(10L)
                .workspaceId(5L)
                .name("Goal")
                .targetAmount(new BigDecimal("500.00"))
                .currentAmount(new BigDecimal("150.00"))
                .progressPercent(new BigDecimal("30.00"))
                .build()

        when:
        service.contribute(dto, 10L)

        then:
        1 * goalRepository.save(goal)
        goal.currentAmount == new BigDecimal("150.00")
        0 * notificationService.publish(_ as Long, _ as String, _ as String, _ as NotificationSeverity)
    }

    def "contribute - should notify when the contribution makes the goal reach its target"() {
        given:
        def currency = Stub(Currency) { getSymbol() >> "ARS" }
        def goal = Goal.builder()
                .id(10L)
                .workspaceId(5L)
                .name("Viaje")
                .currency(currency)
                .currentAmount(new BigDecimal("400.00"))
                .targetAmount(new BigDecimal("500.00"))
                .build()
        def dto = GoalContribution.builder().amount(new BigDecimal("150.00")).build()

        goalRepository.findById(10L) >> Optional.of(goal)
        goalMapper.toRecord(goal) >> GoalRecord.builder()
                .id(10L)
                .workspaceId(5L)
                .name("Viaje")
                .targetAmount(new BigDecimal("500.00"))
                .currentAmount(new BigDecimal("550.00"))
                .progressPercent(new BigDecimal("100.00"))
                .build()

        when:
        service.contribute(dto, 10L)

        then:
        1 * notificationService.publish(5L, "¡Meta de ahorro alcanzada!", "Viaje — \$550.00/\$500.00",
                NotificationSeverity.SUCCESS)
    }

    def "contribute - should not notify again when the goal was already at or past its target"() {
        given:
        def currency = Stub(Currency) { getSymbol() >> "ARS" }
        def goal = Goal.builder()
                .id(10L)
                .workspaceId(5L)
                .name("Viaje")
                .currency(currency)
                .currentAmount(new BigDecimal("500.00"))
                .targetAmount(new BigDecimal("500.00"))
                .build()
        def dto = GoalContribution.builder().amount(new BigDecimal("50.00")).build()

        goalRepository.findById(10L) >> Optional.of(goal)
        goalMapper.toRecord(goal) >> GoalRecord.builder()
                .id(10L)
                .workspaceId(5L)
                .name("Viaje")
                .targetAmount(new BigDecimal("500.00"))
                .currentAmount(new BigDecimal("550.00"))
                .progressPercent(new BigDecimal("110.00"))
                .build()

        when:
        service.contribute(dto, 10L)

        then:
        0 * notificationService.publish(_ as Long, _ as String, _ as String, _ as NotificationSeverity)
    }

    def "contribute - should throw EntityNotFoundException when goal does not exist"() {
        given:
        goalRepository.findById(999L) >> Optional.empty()

        when:
        service.contribute(GoalContribution.builder().amount(new BigDecimal("10.00")).build(), 999L)

        then:
        thrown(EntityNotFoundException)
        0 * goalRepository.save(_ as Goal)
    }

    def "delete - should remove goal when it exists"() {
        given:
        goalRepository.existsById(5L) >> true

        when:
        service.delete(5L)

        then:
        1 * goalRepository.deleteById(5L)
    }

    def "delete - should throw EntityNotFoundException when goal does not exist"() {
        given:
        goalRepository.existsById(999L) >> false

        when:
        service.delete(999L)

        then:
        thrown(EntityNotFoundException)
        0 * goalRepository.deleteById(_ as Long)
    }
}
