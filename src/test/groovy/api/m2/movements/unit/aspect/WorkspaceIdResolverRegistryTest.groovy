package api.m2.movements.unit.aspect

import api.m2.movements.shared.membership.WorkspaceIdResolverRegistry
import api.m2.movements.domain.budgets.Budget
import api.m2.movements.domain.goals.Goal
import api.m2.movements.domain.income.Income
import api.m2.movements.domain.movements.Movement
import api.m2.movements.domain.subscriptions.Subscription
import api.m2.movements.shared.membership.MembershipDomain
import api.m2.movements.shared.exception.EntityNotFoundException
import jakarta.persistence.EntityManager
import spock.lang.Specification
import spock.lang.Unroll

class WorkspaceIdResolverRegistryTest extends Specification {

    EntityManager entityManager = Mock(EntityManager)
    WorkspaceIdResolverRegistry registry = new WorkspaceIdResolverRegistry(entityManager)

    @Unroll
    def "resolve - should return the workspace id of the #domain entity"() {
        given:
        entityManager.find(entityType, 10L) >> Stub(entityType) { getWorkspaceId() >> 100L }

        expect:
        registry.resolve(domain, 10L) == 100L

        where:
        domain                          | entityType
        MembershipDomain.MOVEMENT       | Movement
        MembershipDomain.INCOME         | Income
        MembershipDomain.SUBSCRIPTION   | Subscription
        MembershipDomain.BUDGET         | Budget
        MembershipDomain.GOAL           | Goal
    }

    def "every membership domain maps to a distinct entity and has a not-found message"() {
        expect:
        MembershipDomain.values()*.entityType().toSet().size() == MembershipDomain.values().length
        MembershipDomain.values().every { !it.notFoundMessage().isBlank() }
    }

    def "resolve - should throw EntityNotFoundException with the domain message when the entity does not exist"() {
        given:
        entityManager.find(Goal, 999L) >> null

        when:
        registry.resolve(MembershipDomain.GOAL, 999L)

        then:
        def ex = thrown(EntityNotFoundException)
        ex.message == "Meta de ahorro no encontrada: 999"
    }
}
