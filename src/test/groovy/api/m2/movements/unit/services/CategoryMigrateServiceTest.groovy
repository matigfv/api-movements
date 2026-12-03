package api.m2.movements.unit.services

import api.m2.movements.domain.category.WorkspaceCategoryRepository
import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.domain.movements.Movement
import api.m2.movements.shared.exception.BusinessException
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.dto.category.CategoryMigrateRequest
import api.m2.movements.domain.movements.MovementRepository
import api.m2.movements.application.category.CategoryMigrateService
import api.m2.movements.application.identity.WorkspaceContextService
import spock.lang.Specification

class CategoryMigrateServiceTest extends Specification {

    MovementRepository movementRepository = Mock(MovementRepository)
    WorkspaceCategoryRepository workspaceCategoryRepository = Mock(WorkspaceCategoryRepository)
    WorkspaceContextService workspaceContextService = Mock(WorkspaceContextService)

    CategoryMigrateService service

    def setup() {
        service = new CategoryMigrateService(movementRepository, workspaceCategoryRepository, workspaceContextService)
    }

    def "migrateCategory - should replace fromCategory with toCategory on all matching workspace movements"() {
        given:
        def workspaceId = 10L
        def request = CategoryMigrateRequest.builder().fromCategoryId(1L).toCategoryId(2L).build()
        def fromCategory = Stub(WorkspaceCategory) { getId() >> 1L; getWorkspaceId() >> 10L }
        def toCategory = Stub(WorkspaceCategory) { getId() >> 2L; getWorkspaceId() >> 10L }
        def movement1 = Movement.builder().categories([fromCategory] as Set).build()
        def movement2 = Movement.builder().categories([fromCategory] as Set).build()

        workspaceContextService.getActiveWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(2L) >> Optional.of(toCategory)
        workspaceCategoryRepository.findById(1L) >> Optional.of(fromCategory)
        movementRepository.findByWorkspaceIdAndCategoryId(workspaceId, 1L) >> [movement1, movement2]

        when:
        service.migrateCategory(request)

        then:
        movement1.categories == [toCategory] as Set
        movement2.categories == [toCategory] as Set
        1 * movementRepository.saveAll([movement1, movement2])
    }

    def "migrateCategory - should keep other categories untouched on the movement"() {
        given:
        def workspaceId = 10L
        def request = CategoryMigrateRequest.builder().fromCategoryId(1L).toCategoryId(2L).build()
        def fromCategory = Stub(WorkspaceCategory) { getId() >> 1L; getWorkspaceId() >> 10L }
        def toCategory = Stub(WorkspaceCategory) { getId() >> 2L; getWorkspaceId() >> 10L }
        def otherCategory = Stub(WorkspaceCategory) { getId() >> 3L; getWorkspaceId() >> 10L }
        def movement = Movement.builder().categories([fromCategory, otherCategory] as Set).build()

        workspaceContextService.getActiveWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(2L) >> Optional.of(toCategory)
        workspaceCategoryRepository.findById(1L) >> Optional.of(fromCategory)
        movementRepository.findByWorkspaceIdAndCategoryId(workspaceId, 1L) >> [movement]

        when:
        service.migrateCategory(request)

        then:
        movement.categories == [toCategory, otherCategory] as Set
    }

    def "migrateCategory - should throw BusinessException when fromId equals toId"() {
        given:
        def request = CategoryMigrateRequest.builder().fromCategoryId(5L).toCategoryId(5L).build()

        when:
        service.migrateCategory(request)

        then:
        thrown(BusinessException)
        0 * movementRepository._
    }

    def "migrateCategory - should throw EntityNotFoundException when toCategoryId does not exist"() {
        given:
        def workspaceId = 10L
        def request = CategoryMigrateRequest.builder().fromCategoryId(1L).toCategoryId(99L).build()

        workspaceContextService.getActiveWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(99L) >> Optional.empty()

        when:
        service.migrateCategory(request)

        then:
        thrown(EntityNotFoundException)
        0 * movementRepository.findByWorkspaceIdAndCategoryId(_ as Long, _ as Long)
    }

    def "migrateCategory - should throw EntityNotFoundException when fromCategoryId does not exist"() {
        given:
        def workspaceId = 10L
        def request = CategoryMigrateRequest.builder().fromCategoryId(99L).toCategoryId(1L).build()
        def toCategory = Stub(WorkspaceCategory) { getId() >> 1L; getWorkspaceId() >> 10L }

        workspaceContextService.getActiveWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(1L) >> Optional.of(toCategory)
        workspaceCategoryRepository.findById(99L) >> Optional.empty()

        when:
        service.migrateCategory(request)

        then:
        thrown(EntityNotFoundException)
        0 * movementRepository.findByWorkspaceIdAndCategoryId(_ as Long, _ as Long)
    }

    def "migrateCategory - should do nothing when no movements match fromCategoryId"() {
        given:
        def workspaceId = 10L
        def request = CategoryMigrateRequest.builder().fromCategoryId(1L).toCategoryId(2L).build()
        def fromCategory = Stub(WorkspaceCategory) { getId() >> 1L; getWorkspaceId() >> 10L }
        def toCategory = Stub(WorkspaceCategory) { getId() >> 2L; getWorkspaceId() >> 10L }

        workspaceContextService.getActiveWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(2L) >> Optional.of(toCategory)
        workspaceCategoryRepository.findById(1L) >> Optional.of(fromCategory)
        movementRepository.findByWorkspaceIdAndCategoryId(workspaceId, 1L) >> []

        when:
        service.migrateCategory(request)

        then:
        1 * movementRepository.saveAll([])
    }

    def "migrateCategory - should reject a category that belongs to another workspace"() {
        given:
        def request = CategoryMigrateRequest.builder().fromCategoryId(1L).toCategoryId(2L).build()
        def foreign = Stub(WorkspaceCategory) { getWorkspaceId() >> 99L }

        workspaceContextService.getActiveWorkspaceId() >> 10L
        workspaceCategoryRepository.findById(2L) >> Optional.of(foreign)

        when:
        service.migrateCategory(request)

        then:
        thrown(EntityNotFoundException)
        0 * movementRepository.findByWorkspaceIdAndCategoryId(_ as Long, _ as Long)
    }
}
