package api.m2.movements.unit.services

import api.m2.movements.domain.currencies.Currency
import api.m2.movements.domain.subscriptions.Subscription

import api.m2.movements.domain.identity.WorkspaceRole
import api.m2.movements.application.subscriptions.SubscriptionMapper
import api.m2.movements.dto.identity.WorkspaceMemberDTO
import api.m2.movements.infrastructure.subscriptions.SubscriptionRepository
import api.m2.movements.application.subscriptions.SubscriptionQueryService
import api.m2.movements.application.identity.UserService
import api.m2.movements.application.identity.WorkspaceContextService
import api.m2.movements.application.identity.WorkspaceQueryService
import org.mapstruct.factory.Mappers
import spock.lang.Specification

import java.time.LocalDate

class SubscriptionQueryServiceTest extends Specification {

    SubscriptionMapper subscriptionMapper = Mappers.getMapper(SubscriptionMapper)
    SubscriptionRepository subscriptionRepository = Mock(SubscriptionRepository)
    WorkspaceContextService workspaceContextService = Mock(WorkspaceContextService)
    WorkspaceQueryService workspaceQueryService = Mock(WorkspaceQueryService)
    UserService userService = Mock(UserService)

    SubscriptionQueryService service

    def setup() {
        service = new SubscriptionQueryService(
                subscriptionMapper,
                subscriptionRepository,
                workspaceContextService,
                workspaceQueryService,
                userService
        )
    }

    def "getSubscriptionsBy - should return subscriptions filtered by currency and lastPayment, enriched with workspace and owner names"() {
        given:
        def workspaceId = 10L
        def currencySymbols = ["ARS", "USD"]
        def lastPayment = LocalDate.of(2026, 3, 1)

        def currency = Stub(Currency) { getSymbol() >> "ARS"; getId() >> 1L }
        def subscription = Subscription.builder()
                .id(1L)
                .description("Netflix")
                .amount(new BigDecimal("10.00"))
                .lastPayment(lastPayment)
                .workspaceId(workspaceId)
                .currency(currency)
                .ownerId(1L)
                .build()

        workspaceContextService.getActiveWorkspaceId() >> workspaceId
        workspaceQueryService.findWorkspaceNameById(workspaceId) >> "Familia"
        subscriptionRepository.findByWorkspaceAndCurrencyAndLastPayment(workspaceId, currencySymbols, lastPayment) >> [subscription]
        userService.getUserNamesByIds([1L] as List<Long>) >> [1L: "Matias"]

        when:
        def result = service.getSubscriptionsBy(currencySymbols, lastPayment)

        then:
        result.size() == 1
        result[0].description() == "Netflix"
        result[0].workspaceName() == "Familia"
        result[0].user() == "Matias"
    }

    def "getSubscriptionsBy - should return empty list when no subscriptions match without calling identity for owner names"() {
        given:
        def workspaceId = 10L
        def currencySymbols = ["EUR"]
        def lastPayment = LocalDate.of(2026, 3, 1)

        workspaceContextService.getActiveWorkspaceId() >> workspaceId
        workspaceQueryService.findWorkspaceNameById(workspaceId) >> "Familia"
        subscriptionRepository.findByWorkspaceAndCurrencyAndLastPayment(workspaceId, currencySymbols, lastPayment) >> []

        when:
        def result = service.getSubscriptionsBy(currencySymbols, lastPayment)

        then:
        result.isEmpty()
        0 * userService.getUserNamesByIds(_ as List<Long>)
    }
}
