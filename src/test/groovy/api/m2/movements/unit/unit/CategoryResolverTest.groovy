package api.m2.movements.unit.unit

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

        categoryAddService.getDefaultCategory() >> defaultCategory
        categoryAddService.addCategory(defaultCategory) >> category

        when:
        def result = service.resolveAll(null, workspaceId)

        then:
        1 * workspaceCategoryAssociationService.ensureCategoryInWorkspace(workspaceId, category)
        result == [category]
    }

    def "resolveAll(descriptions) - should resolve default category when descriptions is empty"() {
        given:
        def defaultCategory = "Default Category"
        def workspaceId = 1L
        def category = Stub(Category) { getId() >> 1L }

        categoryAddService.getDefaultCategory() >> defaultCategory
        categoryAddService.addCategory(defaultCategory) >> category

        when:
        def result = service.resolveAll([], workspaceId)

        then:
        1 * workspaceCategoryAssociationService.ensureCategoryInWorkspace(workspaceId, category)
        result == [category]
    }

    def "resolveAll(descriptions) - should resolve every description provided"() {
        given:
        def workspaceId = 1L
        def hogar = Stub(Category) { getId() >> 1L }
        def ocio = Stub(Category) { getId() >> 2L }

        categoryAddService.addCategory("HOGAR") >> hogar
        categoryAddService.addCategory("OCIO") >> ocio

        when:
        def result = service.resolveAll([
                CategoryUpdateRecord.builder().description("HOGAR").build(),
                CategoryUpdateRecord.builder().description("OCIO").build()
        ], workspaceId)

        then:
        1 * workspaceCategoryAssociationService.ensureCategoryInWorkspace(workspaceId, hogar)
        1 * workspaceCategoryAssociationService.ensureCategoryInWorkspace(workspaceId, ocio)
        result == [hogar, ocio]
    }

    def "resolveAll(records) - should resolve default category when records is null"() {
        given:
        def defaultCategory = "Default Category"
        def category = Stub(Category) { getId() >> 1L }

        categoryAddService.getDefaultCategory() >> defaultCategory
        categoryAddService.addCategory(defaultCategory) >> category

        when:
        def result = service.resolveAll(null as List<CategoryUpdateRecord>)

        then:
        result == [category]
    }

    def "resolveAll(records) - should resolve every record provided"() {
        given:
        def record = CategoryUpdateRecord.builder().id(1L).description("Test Category").build()
        def category = Stub(Category) { getId() >> 1L }

        categoryAddService.addCategory("Test Category") >> category

        when:
        def result = service.resolveAll([record])

        then:
        result == [category]
    }
}
