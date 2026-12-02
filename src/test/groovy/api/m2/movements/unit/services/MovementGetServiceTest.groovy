package api.m2.movements.unit.services

import api.m2.movements.domain.category.Category
import api.m2.movements.domain.movements.Movement
import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.application.category.CategoryMapper
import api.m2.movements.application.movements.MovementMapper
import api.m2.movements.application.movements.MovementSearchMapper
import api.m2.movements.domain.movements.MovementSearchCriteria
import org.mapstruct.factory.Mappers
import api.m2.movements.dto.category.CategoryRecord
import api.m2.movements.dto.movements.MovementRecord
import api.m2.movements.dto.movements.MovementSearchFilterRecord
import api.m2.movements.domain.movements.MovementRepository
import api.m2.movements.domain.category.WorkspaceCategoryRepository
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

class MovementGetServiceTest extends Specification {

    MovementRepository movementRepository = Mock(MovementRepository)
    MovementMapper movementMapper = Mock(MovementMapper)
    CategoryMapper categoryMapper = Mock(CategoryMapper)
    WorkspaceContextService workspaceContextService = Mock(WorkspaceContextService)
    WorkspaceCategoryRepository workspaceCategoryRepository = Mock(WorkspaceCategoryRepository)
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
                new MovementRecordAssembler(movementMapper, categoryMapper, workspaceCategoryRepository,
                        workspaceQueryService, userService)
        )
        workspaceQueryService.findWorkspaceNameById(_ as Long) >> "Familia"
        userService.getUserNamesByIds(_ as List<Long>) >> [:]
        movementItemService.getItemsByMovementIds(_ as List<Long>) >> [:]
    }

    def "getExpensesBy - should enrich movements with icons from workspace categories"() {
        given:
        def filter = MovementSearchFilterRecord.builder().build()
        def pageable = PageRequest.of(0, 10)

        def category1 = Stub(Category) { getId() >> 1L }
        def category2 = Stub(Category) { getId() >> 2L }

        def movement1 = Stub(Movement) { getCategories() >> ([category1] as Set) }
        def movement2 = Stub(Movement) { getCategories() >> ([category2] as Set) }

        def workspaceCategory1 = Stub(WorkspaceCategory) {
            getCategory() >> category1
            getIconName() >> "HomeOutlined"
            getIconColor() >> "#faad14"
        }
        def workspaceCategory2 = Stub(WorkspaceCategory) {
            getCategory() >> category2
            getIconName() >> "CarOutlined"
            getIconColor() >> "#1890ff"
        }

        def baseRecord1 = Stub(MovementRecord) { id() >> 1L }
        def baseRecord2 = Stub(MovementRecord) { id() >> 2L }

        def enrichedCategory1 = Stub(CategoryRecord) {
            iconName() >> "HomeOutlined"
            iconColor() >> "#faad14"
        }
        def enrichedCategory2 = Stub(CategoryRecord) {
            iconName() >> "CarOutlined"
            iconColor() >> "#1890ff"
        }

        workspaceContextService.getActiveWorkspaceId() >> 1L
        movementRepository.getExpenseBy([1L], MovementSearchCriteria.builder().build(), pageable) >> new PageImpl([movement1, movement2])
        workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(1L) >> [workspaceCategory1, workspaceCategory2]

        movementMapper.toRecord(movement1) >> baseRecord1
        movementMapper.toRecord(movement2) >> baseRecord2

        when:
        def result = service.getExpensesBy(filter, pageable)

        then:
        1 * categoryMapper.toRecordWithIcons(category1, workspaceCategory1) >> enrichedCategory1
        1 * categoryMapper.toRecordWithIcons(category2, workspaceCategory2) >> enrichedCategory2
        result.content.size() == 2
        result.content[0].categories() == [enrichedCategory1]
        result.content[1].categories() == [enrichedCategory2]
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
        workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(1L) >> []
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
        workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(1L) >> []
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
        workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(1L) >> []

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
        workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(1L) >> []
        movementMapper.toRecord(movement) >> baseRecord

        when:
        def result = service.getExpensesBy(filter, pageable)

        then:
        result.content.size() == 1
        result.content[0].categories().isEmpty()
        0 * categoryMapper.toRecordWithIcons(_, _)
    }

    def "getExpensesBy - should use default icons when category not in workspace"() {
        given:
        def filter = MovementSearchFilterRecord.builder().build()
        def pageable = PageRequest.of(0, 10)

        def category = Stub(Category) { getId() >> 99L }
        def movement = Stub(Movement) { getCategories() >> ([category] as Set) }

        def baseRecord = Stub(MovementRecord) { id() >> 1L }

        def enrichedCategoryWithDefaults = Stub(CategoryRecord) {
            iconName() >> "QuestionOutlined"
            iconColor() >> "#d9d9d9"
        }

        workspaceContextService.getActiveWorkspaceId() >> 1L
        movementRepository.getExpenseBy([1L], MovementSearchCriteria.builder().build(), pageable) >> new PageImpl([movement])
        workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(1L) >> []
        movementMapper.toRecord(movement) >> baseRecord

        when:
        def result = service.getExpensesBy(filter, pageable)

        then:
        1 * categoryMapper.toRecordWithIcons(category, null) >> enrichedCategoryWithDefaults
        result.content.size() == 1
        result.content[0].categories() == [enrichedCategoryWithDefaults]
    }
}
