package api.m2.movements.unit.services

import api.m2.movements.application.category.CategoryAddService
import api.m2.movements.domain.category.Category
import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.shared.exception.BusinessException
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.shared.exception.PermissionDeniedException
import api.m2.movements.application.category.WorkspaceCategoryMapper
import api.m2.movements.dto.category.CategoryPatchRequest
import api.m2.movements.dto.category.CategoryRecord
import api.m2.movements.event.category.CategoryUpdatedEvent
import api.m2.movements.domain.category.WorkspaceCategoryRepository
import api.m2.movements.application.category.WorkspaceCategoryAssociationService
import api.m2.movements.application.category.WorkspaceCategoryService
import api.m2.movements.application.identity.WorkspaceContextService
import org.springframework.context.ApplicationEventPublisher
import spock.lang.Specification

class WorkspaceCategoryServiceTest extends Specification {

    WorkspaceCategoryRepository workspaceCategoryRepository = Mock(WorkspaceCategoryRepository)
    WorkspaceCategoryAssociationService associationService = Mock(WorkspaceCategoryAssociationService)
    WorkspaceCategoryMapper workspaceCategoryMapper = Mock(WorkspaceCategoryMapper)
    WorkspaceContextService workspaceContextService = Mock(WorkspaceContextService)
    CategoryAddService categoryAddService = Mock(CategoryAddService)
    ApplicationEventPublisher eventPublisher = Mock(ApplicationEventPublisher)

    WorkspaceCategoryService service

    def setup() {
        service = new WorkspaceCategoryService(
                workspaceCategoryRepository,
                associationService,
                workspaceCategoryMapper,
                workspaceContextService,
                categoryAddService,
                eventPublisher
        )
    }

    def "getActiveCategories - should return categories for workspace"() {
        given:
        def workspaceId = 1L
        def workspaceCategory = Stub(WorkspaceCategory)
        def categoryRecord = CategoryRecord.builder().id(1L).description("COMIDA").isActive(true).isDeletable(true).build()

        workspaceContextService.getActiveWorkspaceId() >> workspaceId
        workspaceCategoryMapper.toRecordList(_ as List) >> [categoryRecord]
        workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(workspaceId) >> [workspaceCategory]

        when:
        def result = service.getActiveCategories()

        then:
        result.size() == 1
        result[0].description() == "COMIDA"
    }

    def "addCategory - should associate the category to the active writable workspace and map the result"() {
        given:
        def description = "NUEVA_CATEGORIA"
        def workspaceCategory = Stub(WorkspaceCategory)
        def categoryRecord = CategoryRecord.builder().id(1L).description(description).isActive(true).isDeletable(true).build()

        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        associationService.addCategory(1L, description) >> workspaceCategory
        workspaceCategoryMapper.toRecord(workspaceCategory) >> categoryRecord

        when:
        def result = service.addCategory(description)

        then:
        result.description() == description
    }

    def "deleteCategory - should delete category from workspace"() {
        given:
        def workspaceId = 1L
        def workspaceCategoryId = 10L
        def category = Stub(Category) { isDeletable() >> true }
        def workspaceCategory = Mock(WorkspaceCategory) {
            getWorkspaceId() >> workspaceId
            getCategory() >> category
        }

        workspaceContextService.getActiveWritableWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(workspaceCategoryId) >> Optional.of(workspaceCategory)

        when:
        service.deleteCategory(workspaceCategoryId)

        then:
        1 * workspaceCategory.setActive(false)
        1 * workspaceCategoryRepository.save(workspaceCategory)
    }

    def "deleteCategory - should throw EntityNotFoundException when category not found"() {
        given:
        def workspaceId = 1L
        def workspaceCategoryId = 999L

        workspaceContextService.getActiveWritableWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(workspaceCategoryId) >> Optional.empty()

        when:
        service.deleteCategory(workspaceCategoryId)

        then:
        thrown(EntityNotFoundException)
    }

    def "deleteCategory - should throw PermissionDeniedException when category belongs to different workspace"() {
        given:
        def workspaceId = 1L
        def workspaceCategoryId = 10L
        def workspaceCategory = Stub(WorkspaceCategory) {
            getWorkspaceId() >> 999L
        }

        workspaceContextService.getActiveWritableWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(workspaceCategoryId) >> Optional.of(workspaceCategory)

        when:
        service.deleteCategory(workspaceCategoryId)

        then:
        thrown(PermissionDeniedException)
    }

    def "deleteCategory - should throw BusinessException when category is not deletable"() {
        given:
        def workspaceId = 1L
        def workspaceCategoryId = 10L
        def category = Stub(Category) { isDeletable() >> false }
        def workspaceCategory = Stub(WorkspaceCategory) {
            getWorkspaceId() >> workspaceId
            getCategory() >> category
        }

        workspaceContextService.getActiveWritableWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(workspaceCategoryId) >> Optional.of(workspaceCategory)

        when:
        service.deleteCategory(workspaceCategoryId)

        then:
        thrown(BusinessException)
    }

    def workspaceCategory(Long id, Long categoryId, String description, boolean active = true) {
        WorkspaceCategory.builder()
                .id(id)
                .workspaceId(10L)
                .isActive(active)
                .category(Category.builder().id(categoryId).description(description).build())
                .build()
    }

    def "updateCategory - should point the workspace category to the new name without touching the shared category"() {
        given:
        def current = workspaceCategory(1L, 5L, "COMIDA")
        def shared = current.category
        def target = Category.builder().id(6L).description("ALIMENTOS").build()
        def request = CategoryPatchRequest.builder()
                .description("alimentos")
                .iconName("HomeOutlined")
                .iconColor("#faad14")
                .build()

        workspaceContextService.getActiveWritableWorkspaceId() >> 10L
        workspaceCategoryRepository.findById(1L) >> Optional.of(current)
        categoryAddService.addCategory("alimentos") >> target
        workspaceCategoryRepository.findByWorkspaceIdAndCategoryId(10L, 6L) >> Optional.empty()

        when:
        service.updateCategory(1L, request)

        then:
        current.category.is(target)
        shared.description == "COMIDA"
        current.iconName == "HomeOutlined"
        current.iconColor == "#faad14"
        0 * workspaceCategoryRepository.mergeInto(_ as Long, _ as Long)
        1 * workspaceCategoryRepository.save(current) >> current
        1 * eventPublisher.publishEvent(_ as CategoryUpdatedEvent)
    }

    def "updateCategory - should merge the history of a deleted category with the same name"() {
        given:
        def current = workspaceCategory(1L, 5L, "COMIDA")
        def deleted = workspaceCategory(2L, 6L, "ALIMENTOS", false)

        workspaceContextService.getActiveWritableWorkspaceId() >> 10L
        workspaceCategoryRepository.findById(1L) >> Optional.of(current)
        categoryAddService.addCategory("ALIMENTOS") >> deleted.category
        workspaceCategoryRepository.findByWorkspaceIdAndCategoryId(10L, 6L) >> Optional.of(deleted)

        when:
        service.updateCategory(1L, CategoryPatchRequest.builder().description("ALIMENTOS").build())

        then:
        1 * workspaceCategoryRepository.mergeInto(2L, 1L)
        1 * workspaceCategoryRepository.save(current) >> current
        current.category.is(deleted.category)
    }

    def "updateCategory - should reject a name already active in the workspace"() {
        given:
        def current = workspaceCategory(1L, 5L, "COMIDA")
        def existing = workspaceCategory(2L, 6L, "ALIMENTOS")

        workspaceContextService.getActiveWritableWorkspaceId() >> 10L
        workspaceCategoryRepository.findById(1L) >> Optional.of(current)
        categoryAddService.addCategory("ALIMENTOS") >> existing.category
        workspaceCategoryRepository.findByWorkspaceIdAndCategoryId(10L, 6L) >> Optional.of(existing)

        when:
        service.updateCategory(1L, CategoryPatchRequest.builder().description("ALIMENTOS").build())

        then:
        thrown(BusinessException)
        0 * workspaceCategoryRepository.save(_ as WorkspaceCategory)
        0 * workspaceCategoryRepository.mergeInto(_ as Long, _ as Long)
    }

    def "updateCategory - should reject renaming #reserved"() {
        given:
        def current = workspaceCategory(1L, 5L, reserved)

        workspaceContextService.getActiveWritableWorkspaceId() >> 10L
        workspaceCategoryRepository.findById(1L) >> Optional.of(current)
        categoryAddService.addCategory("OTRA") >> Category.builder().id(6L).description("OTRA").build()

        when:
        service.updateCategory(1L, CategoryPatchRequest.builder().description("OTRA").build())

        then:
        thrown(BusinessException)
        0 * workspaceCategoryRepository.save(_ as WorkspaceCategory)

        where:
        reserved << ["SIN CATEGORIA", "SERVICIOS", "HOGAR"]
    }

    def "updateCategory - should allow changing the icon of a reserved category when the name is unchanged"() {
        given:
        def current = workspaceCategory(1L, 5L, "HOGAR")

        workspaceContextService.getActiveWritableWorkspaceId() >> 10L
        workspaceCategoryRepository.findById(1L) >> Optional.of(current)
        categoryAddService.addCategory("hogar") >> current.category

        when:
        service.updateCategory(1L, CategoryPatchRequest.builder().description("hogar").iconName("HomeOutlined").build())

        then:
        current.iconName == "HomeOutlined"
        1 * workspaceCategoryRepository.save(current) >> current
    }

    def "updateCategory - should update only iconName when provided"() {
        given:
        def categoryId = 1L
        def workspaceId = 10L
        def request = CategoryPatchRequest.builder().iconName("CarOutlined").build()

        def workspaceCategory = Mock(WorkspaceCategory) {
            getWorkspaceId() >> workspaceId
        }
        def categoryRecord = CategoryRecord.builder()
                .id(categoryId)
                .description("Transporte")
                .isActive(true)
                .isDeletable(true)
                .iconName("CarOutlined")
                .iconColor("#1890ff")
                .build()

        workspaceContextService.getActiveWritableWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(categoryId) >> Optional.of(workspaceCategory)
        workspaceCategoryRepository.save(workspaceCategory) >> workspaceCategory
        workspaceCategoryMapper.toRecord(workspaceCategory) >> categoryRecord

        when:
        def result = service.updateCategory(categoryId, request)

        then:
        0 * categoryAddService.addCategory(_ as String)
        1 * workspaceCategory.setIconName("CarOutlined")
        0 * workspaceCategory.setIconColor(_)
        1 * eventPublisher.publishEvent(_ as CategoryUpdatedEvent)
        result.iconName() == "CarOutlined"
    }

    def "updateCategory - should update only iconColor when provided"() {
        given:
        def categoryId = 1L
        def workspaceId = 10L
        def request = CategoryPatchRequest.builder().iconColor("#52c41a").build()

        def workspaceCategory = Mock(WorkspaceCategory) {
            getWorkspaceId() >> workspaceId
        }
        def categoryRecord = CategoryRecord.builder()
                .id(categoryId)
                .description("Salud")
                .isActive(true)
                .isDeletable(true)
                .iconName("MedicineBoxOutlined")
                .iconColor("#52c41a")
                .build()

        workspaceContextService.getActiveWritableWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(categoryId) >> Optional.of(workspaceCategory)
        workspaceCategoryRepository.save(workspaceCategory) >> workspaceCategory
        workspaceCategoryMapper.toRecord(workspaceCategory) >> categoryRecord

        when:
        def result = service.updateCategory(categoryId, request)

        then:
        0 * workspaceCategory.setIconName(_)
        1 * workspaceCategory.setIconColor("#52c41a")
        1 * eventPublisher.publishEvent(_ as CategoryUpdatedEvent)
        result.iconColor() == "#52c41a"
    }

    def "updateCategory - should throw EntityNotFoundException when category not found"() {
        given:
        def categoryId = 999L
        def request = CategoryPatchRequest.builder().description("Nueva Desc").build()

        workspaceCategoryRepository.findById(categoryId) >> Optional.empty()

        when:
        service.updateCategory(categoryId, request)

        then:
        thrown(EntityNotFoundException)
        0 * eventPublisher.publishEvent(_)
    }

    def "updateCategory - should throw PermissionDeniedException when category not in active workspace"() {
        given:
        def categoryId = 1L
        def workspaceId = 10L
        def request = CategoryPatchRequest.builder().description("Nueva Desc").build()

        def workspaceCategory = Mock(WorkspaceCategory) {
            getWorkspaceId() >> 999L
        }

        workspaceContextService.getActiveWritableWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(categoryId) >> Optional.of(workspaceCategory)

        when:
        service.updateCategory(categoryId, request)

        then:
        thrown(PermissionDeniedException)
        0 * eventPublisher.publishEvent(_)
    }
}
