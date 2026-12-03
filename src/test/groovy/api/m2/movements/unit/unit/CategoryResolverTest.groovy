package api.m2.movements.unit.unit

import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.domain.category.Category
import api.m2.movements.dto.category.CategoryUpdateRecord
import api.m2.movements.application.category.CategoryAddService
import api.m2.movements.application.category.CategoryResolver
import api.m2.movements.application.category.WorkspaceCategoryAssociationService
import spock.lang.Specification
import spock.lang.Subject

class CategoryResolverTest extends Specification {

    CategoryAddService categoryAddService = Mock(CategoryAddService)
    WorkspaceCategoryAssociationService workspaceCategoryAssociationService = Mock(WorkspaceCategoryAssociationService)

    @Subject
    CategoryResolver service

    def setup() {
        service = new CategoryResolver(categoryAddService, workspaceCategoryAssociationService)
    }

    def "resolveAll(descriptions) - should resolve default category when descriptions is null"() {
        given:
        def defaultCategory = "Default Category"
        def workspaceId = 1L
        def category = Stub(Category) { getId() >> 1L }
        def categoryInWorkspace = Stub(WorkspaceCategory)

        categoryAddService.getDefaultCategory() >> defaultCategory
        categoryAddService.addCategory(defaultCategory) >> category

        when:
        def result = service.resolveAll(null, workspaceId)

        then:
        1 * workspaceCategoryAssociationService.ensureCategoryInWorkspace(workspaceId, category) >> categoryInWorkspace
        result == [categoryInWorkspace]
    }

    def "resolveAll(descriptions) - should resolve default category when descriptions is empty"() {
        given:
        def defaultCategory = "Default Category"
        def workspaceId = 1L
        def category = Stub(Category) { getId() >> 1L }
        def categoryInWorkspace = Stub(WorkspaceCategory)

        categoryAddService.getDefaultCategory() >> defaultCategory
        categoryAddService.addCategory(defaultCategory) >> category

        when:
        def result = service.resolveAll([], workspaceId)

        then:
        1 * workspaceCategoryAssociationService.ensureCategoryInWorkspace(workspaceId, category) >> categoryInWorkspace
        result == [categoryInWorkspace]
    }

    def "resolveAll(descriptions) - should resolve every description provided"() {
        given:
        def workspaceId = 1L
        def hogar = Stub(Category) { getId() >> 1L }
        def hogarInWorkspace = Stub(WorkspaceCategory)
        def ocio = Stub(Category) { getId() >> 2L }
        def ocioInWorkspace = Stub(WorkspaceCategory)

        categoryAddService.addCategory("HOGAR") >> hogar
        categoryAddService.addCategory("OCIO") >> ocio

        when:
        def result = service.resolveAll([
                CategoryUpdateRecord.builder().description("HOGAR").build(),
                CategoryUpdateRecord.builder().description("OCIO").build()
        ], workspaceId)

        then:
        1 * workspaceCategoryAssociationService.ensureCategoryInWorkspace(workspaceId, hogar) >> hogarInWorkspace
        1 * workspaceCategoryAssociationService.ensureCategoryInWorkspace(workspaceId, ocio) >> ocioInWorkspace
        result == [hogarInWorkspace, ocioInWorkspace]
    }
}
