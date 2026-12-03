package api.m2.movements.integration

import api.m2.movements.domain.budgets.Budget
import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.domain.movements.Movement
import api.m2.movements.domain.movements.MovementType
import api.m2.movements.infrastructure.budgets.datasource.jpa.BudgetJpaRepository
import api.m2.movements.infrastructure.movements.datasource.jpa.MovementJpaRepository
import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceContext
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType

import java.time.LocalDate

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*

class WorkspaceCategoryIntegrationTest extends BaseControllerIntegrationTest {

    @Autowired
    MovementJpaRepository movementRepository

    @Autowired
    BudgetJpaRepository budgetRepository

    @PersistenceContext
    EntityManager entityManager

    def movement(WorkspaceCategory... categories) {
        movementRepository.saveAndFlush(Movement.builder()
                .amount(new BigDecimal("200.00"))
                .description("Compra")
                .type(MovementType.DEBITO)
                .date(LocalDate.now())
                .ownerId(testUserId)
                .workspaceId(testWorkspaceId)
                .currency(testCurrency)
                .categories(categories as Set)
                .build())
    }

    def budget(WorkspaceCategory category, String amount) {
        budgetRepository.saveAndFlush(Budget.builder()
                .workspaceId(testWorkspaceId)
                .category(category)
                .currency(testCurrency)
                .amount(new BigDecimal(amount))
                .build())
    }

    def rename(Long id, String description) {
        entityManager.flush()
        entityManager.clear()
        def result = mockMvc.perform(patch("/v1/workspace/categories/{id}", id)
                .with(jwtAuth())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString([description: description])))
        entityManager.flush()
        entityManager.clear()
        return result
    }

    def "PATCH category - should rename it only for the active workspace and keep its movements"() {
        given:
        def mine = getOrCreateCategory("RENAME_COMIDA")
        def theirs = getOrCreateCategory("RENAME_COMIDA", 999L)
        def saved = movement(mine)

        when:
        def result = rename(mine.id, "rename_alimentos")

        then:
        result.andExpect(status().isOk()).andExpect(jsonPath('$.description').value("RENAME_ALIMENTOS"))
        workspaceCategoryJpaRepository.findById(theirs.id).get().description == "RENAME_COMIDA"
        movementRepository.findById(saved.id).get().categories*.description == ["RENAME_ALIMENTOS"]
    }

    def "PATCH category - should merge the history of a deleted category with the same name"() {
        given:
        def current = getOrCreateCategory("MERGE_CURRENT")
        def deleted = getOrCreateCategory("MERGE_DELETED")
        deleted.active = false
        workspaceCategoryJpaRepository.saveAndFlush(deleted)
        def onlyDeleted = movement(deleted)
        def both = movement(current, deleted)
        def keptBudget = budget(current, "100.00")
        def droppedBudget = budget(deleted, "999.00")

        when:
        def result = rename(current.id, "MERGE_DELETED")

        then:
        result.andExpect(status().isOk())
        workspaceCategoryJpaRepository.findById(deleted.id).isEmpty()
        movementRepository.findById(onlyDeleted.id).get().categories*.id == [current.id]
        movementRepository.findById(both.id).get().categories*.id == [current.id]
        budgetRepository.findById(keptBudget.id).get().category.id == current.id
        budgetRepository.findById(droppedBudget.id).isEmpty()
    }

    def "PATCH category - should reject a name already active in the workspace"() {
        given:
        def current = getOrCreateCategory("CLASH_ONE")
        getOrCreateCategory("CLASH_TWO")

        when:
        def result = rename(current.id, "CLASH_TWO")

        then:
        result.andExpect(status().isBadRequest())
    }

    def "DELETE category - should deactivate it and keep it on its movements"() {
        given:
        def category = getOrCreateCategory("SOFT_DELETE")
        def saved = movement(category)

        when:
        def result = mockMvc.perform(delete("/v1/workspace/categories/{id}", category.id).with(jwtAuth()))
        entityManager.flush()
        entityManager.clear()

        then:
        result.andExpect(status().is2xxSuccessful())
        !workspaceCategoryJpaRepository.findById(category.id).get().active
        movementRepository.findById(saved.id).get().categories*.description == ["SOFT_DELETE"]
    }
}
