package api.m2.movements.unit.services

import api.m2.movements.domain.movements.Movement
import api.m2.movements.application.movements.MovementMapper
import api.m2.movements.application.movements.MovementSearchMapper
import api.m2.movements.domain.movements.MovementSearchCriteria
import org.mapstruct.factory.Mappers
import api.m2.movements.dto.movements.MovementRecord
import api.m2.movements.dto.movements.MovementSearchFilterRecord
import api.m2.movements.domain.movements.MovementRepository
import api.m2.movements.application.movements.MovementGetService
import api.m2.movements.application.movements.MovementRecordAssembler
import api.m2.movements.application.movements.MovementItemService
import api.m2.movements.application.identity.UserService
import api.m2.movements.application.identity.WorkspaceContextService
import api.m2.movements.application.identity.WorkspaceQueryService
import api.m2.movements.dto.identity.WorkspaceBaseRecord
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class MovementGetServiceTest extends Specification {

    MovementRepository movementRepository = Mock(MovementRepository)
    MovementMapper movementMapper = Mock(MovementMapper)
    WorkspaceContextService workspaceContextService = Mock(WorkspaceContextService)
    WorkspaceQueryService workspaceQueryService = Mock(WorkspaceQueryService)
    UserService userService = Mock(UserService)
    MovementItemService movementItemService = Mock(MovementItemService)

    MovementGetService service

    def setup() {
        service = new MovementGetService(
                movementRepository,
                movementMapper,
                Mappers.getMapper(MovementSearchMapper),
                workspaceContextService,
                movementItemService,
                new MovementRecordAssembler(movementMapper, workspaceQueryService, userService),
                Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC)
        )
        workspaceQueryService.findWorkspaceNameById(_ as Long) >> "Familia"
        userService.getUserNamesByIds(_ as List<Long>) >> [:]
        movementItemService.getItemsByMovementIds(_ as List<Long>) >> [:]
    }

    def "getExpensesBy - should enrich movement with owner and workspace metadata"() {
        given:
        def filter = MovementSearchFilterRecord.builder().build()
        def pageable = PageRequest.of(0, 10)

        def movement = Stub(Movement) {
            getCategories() >> ([] as Set)
            getOwnerId() >> 7L
            getExchangeRate() >> new BigDecimal("1.5")
        }
        def baseRecord = Stub(MovementRecord) { id() >> 1L }

        workspaceContextService.getActiveWorkspaceId() >> 1L
        movementRepository.getExpenseBy([1L], MovementSearchCriteria.builder().build(), pageable) >> new PageImpl([movement])
        movementMapper.toRecord(movement) >> baseRecord
        workspaceQueryService.findWorkspaceNameById(1L) >> "Familia"

        when:
        def result = service.getExpensesBy(filter, pageable)

        then:
        1 * userService.getUserNamesByIds([7L]) >> [7L: "Matias"]
        def metadata = result.content[0].metadata()
        metadata.workspace() == WorkspaceBaseRecord.builder().id(1L).name("Familia").build()
        metadata.owner().givenName() == "Matias"
        metadata.owner().id() == 7L
        metadata.exchangeRate() == new BigDecimal("1.5")
    }

    def "getExpensesBy - batches the categories fetch for the whole page instead of one query per movement"() {
        given:
        def filter = MovementSearchFilterRecord.builder().build()
        def pageable = PageRequest.of(0, 10)

        def movement1 = Stub(Movement) { getId() >> 1L; getCategories() >> ([] as Set) }
        def movement2 = Stub(Movement) { getId() >> 2L; getCategories() >> ([] as Set) }
        def baseRecord1 = Stub(MovementRecord) { id() >> 1L }
        def baseRecord2 = Stub(MovementRecord) { id() >> 2L }

        workspaceContextService.getActiveWorkspaceId() >> 1L
        movementRepository.getExpenseBy([1L], MovementSearchCriteria.builder().build(), pageable) >> new PageImpl([movement1, movement2])
        movementMapper.toRecord(movement1) >> baseRecord1
        movementMapper.toRecord(movement2) >> baseRecord2

        when:
        service.getExpensesBy(filter, pageable)

        then:
        1 * movementRepository.findByIdInFetchingCategories([1L, 2L]) >> []
    }

    def "getExpensesBy - should return empty page when user has no workspaces"() {
        given:
        def filter = MovementSearchFilterRecord.builder().build()
        def pageable = PageRequest.of(0, 10)

        workspaceContextService.getActiveWorkspaceId() >> 1L
        movementRepository.getExpenseBy([1L], MovementSearchCriteria.builder().build(), pageable) >> new PageImpl([])

        when:
        def result = service.getExpensesBy(filter, pageable)

        then:
        result.content.isEmpty()
    }

    def "getExpensesBy - should handle movements with no categories"() {
        given:
        def filter = MovementSearchFilterRecord.builder().build()
        def pageable = PageRequest.of(0, 10)

        def movement = Stub(Movement) { getCategories() >> ([] as Set) }
        def baseRecord = Stub(MovementRecord) { id() >> 1L }

        workspaceContextService.getActiveWorkspaceId() >> 1L
        movementRepository.getExpenseBy([1L], MovementSearchCriteria.builder().build(), pageable) >> new PageImpl([movement])
        movementMapper.toRecord(movement) >> baseRecord

        when:
        def result = service.getExpensesBy(filter, pageable)

        then:
        result.content.size() == 1
        result.content[0].categories().isEmpty()
    }

    def "getExpensesBy - currentStatement asks for the range of the still open statement"() {
        given: "today is past the November closing (27th), so December is the open statement"
        def filter = MovementSearchFilterRecord.builder().currentStatement(true).build()
        def pageable = PageRequest.of(0, 10)
        workspaceContextService.getActiveWorkspaceId() >> 1L

        when:
        service.getExpensesBy(filter, pageable)

        then:
        1 * movementRepository.getExpenseBy([1L], {
            it.closingFrom() == LocalDate.parse("2026-11-28") &&
                    it.closingTo() == LocalDate.parse("2026-12-30") &&
                    it.monthFrom() == LocalDate.parse("2026-11-01") &&
                    it.monthTo() == LocalDate.parse("2026-11-30")
        }, pageable) >> new PageImpl([])
    }
}
