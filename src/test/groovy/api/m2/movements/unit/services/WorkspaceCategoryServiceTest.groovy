package api.m2.movements.unit.services

import api.m2.movements.domain.category.Category
import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.shared.exception.BusinessException
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.shared.exception.PermissionDeniedException
import api.m2.movements.application.category.WorkspaceCategoryMapper
import api.m2.movements.dto.category.CategoryPatchRequest
import api.m2.movements.dto.category.CategoryRecord
import api.m2.movements.event.category.CategoryUpdatedEvent
import api.m2.movements.infrastructure.category.CategoryRepository
import api.m2.movements.infrastructure.category.WorkspaceCategoryRepository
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
    CategoryRepository categoryRepository = Mock(CategoryRepository)
    ApplicationEventPublisher eventPublisher = Mock(ApplicationEventPublisher)

    WorkspaceCategoryService service

    def setup() {
        service = new WorkspaceCategoryService(
                workspaceCategoryRepository,
                associationService,
                workspaceCategoryMapper,
                workspaceContextService,
                categoryRepository,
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
        def workspaceCategory = Stub(WorkspaceCategory) {
            getWorkspaceId() >> workspaceId
            getCategory() >> category
        }

        workspaceContextService.getActiveWritableWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(workspaceCategoryId) >> Optional.of(workspaceCategory)

        when:
        service.deleteCategory(workspaceCategoryId)

        then:
        1 * workspaceCategoryRepository.delete(workspaceCategory)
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

    def "updateCategory - should update all fields successfully"() {
        given:
        def categoryId = 1L
        def workspaceId = 10L
        def request = CategoryPatchRequest.builder()
                .description("Hogar Actualizado")
                .iconName("HomeOutlined")
                .iconColor("#faad14")
                .build()

        def category = Mock(Category)
        def workspaceCategory = Mock(WorkspaceCategory) {
            getWorkspaceId() >> workspaceId
            getCategory() >> category
        }
        def categoryRecord = CategoryRecord.builder()
                .id(categoryId)
                .description("Hogar Actualizado")
                .isActive(true)
                .isDeletable(true)
                .iconName("HomeOutlined")
                .iconColor("#faad14")
                .build()

        workspaceContextService.getActiveWritableWorkspaceId() >> workspaceId
        workspaceCategoryRepository.findById(categoryId) >> Optional.of(workspaceCategory)
        workspaceCategoryRepository.save(workspaceCategory) >> workspaceCategory
        workspaceCategoryMapper.toRecord(workspaceCategory) >> categoryRecord

        when:
        def result = service.updateCategory(categoryId, request)

        then:
        1 * category.setDescription("Hogar Actualizado")
        1 * categoryRepository.save(category)
        1 * workspaceCategory.setIconName("HomeOutlined")
        1 * workspaceCategory.setIconColor("#faad14")
        1 * eventPublisher.publishEvent(_ as CategoryUpdatedEvent)
        result.description() == "Hogar Actualizado"
        result.iconName() == "HomeOutlined"
        result.iconColor() == "#faad14"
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
        0 * categoryRepository.save(_)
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
