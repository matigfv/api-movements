package api.m2.movements.unit.services

import api.m2.movements.dto.identity.UserMe
import api.m2.movements.domain.currencies.Currency
import api.m2.movements.domain.subscriptions.Subscription

import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.application.subscriptions.SubscriptionMapper
import api.m2.movements.dto.currencies.CurrencyRecord
import api.m2.movements.event.subscriptions.ServiceDeletedEvent
import api.m2.movements.dto.subscriptions.SubscriptionToAdd
import api.m2.movements.dto.subscriptions.UpdateSubscriptionRecord
import api.m2.movements.event.subscriptions.SubscriptionMovementSyncEvent
import api.m2.movements.event.subscriptions.SubscriptionPaidEvent
import api.m2.movements.domain.notifications.NotificationSeverity
import api.m2.movements.infrastructure.subscriptions.SubscriptionRepository
import api.m2.movements.application.currencies.CurrencyAddService
import api.m2.movements.application.currencies.WorkspaceCurrencyService
import api.m2.movements.application.notifications.NotificationService
import api.m2.movements.application.subscriptions.SubscriptionAddService
import api.m2.movements.application.identity.UserService
import api.m2.movements.application.identity.WorkspaceContextService
import api.m2.movements.application.identity.WorkspaceQueryService
import org.mapstruct.factory.Mappers
import org.springframework.context.ApplicationEventPublisher
import spock.lang.Specification

import java.time.LocalDate
import java.time.ZoneOffset

class SubscriptionAddServiceTest extends Specification {

    SubscriptionMapper subscriptionMapper = Mappers.getMapper(SubscriptionMapper)
    SubscriptionRepository subscriptionRepository = Mock(SubscriptionRepository)
    CurrencyAddService currencyAddService = Mock(CurrencyAddService)
    WorkspaceCurrencyService workspaceCurrencyService = Mock(WorkspaceCurrencyService)
    UserService userService = Mock(UserService)
    WorkspaceContextService workspaceContextService = Mock(WorkspaceContextService)
    WorkspaceQueryService workspaceQueryService = Mock(WorkspaceQueryService)
    ApplicationEventPublisher eventPublisher = Mock(ApplicationEventPublisher)
    NotificationService notificationService = Mock(NotificationService)

    SubscriptionAddService service

    def setup() {
        service = new SubscriptionAddService(
                subscriptionMapper,
                subscriptionRepository,
                currencyAddService,
                workspaceCurrencyService,
                userService,
                workspaceContextService,
                workspaceQueryService,
                eventPublisher,
                notificationService
        )
        workspaceQueryService.findWorkspaceNameById(_ as Long) >> "Familia"
        userService.getUserNamesByIds(_ as List<Long>) >> [1L: "Matias"]
    }

    def buildSubscription(Long workspaceId, LocalDate lastPayment = null) {
        def currency = Stub(Currency) { getSymbol() >> "ARS"; getId() >> 1L }
        return Subscription.builder()
                .id(1L)
                .description("Netflix")
                .amount(new BigDecimal("10.00"))
                .lastPayment(lastPayment)
                .workspaceId(workspaceId)
                .currency(currency)
                .ownerId(1L)
                .build()
    }

    def "save - should ensure currency is associated to the workspace"() {
        given:
        def currency = Stub(Currency) { getSymbol() >> "ARS"; getId() >> 1L }
        def dto = SubscriptionToAdd.builder()
                .description("Netflix")
                .amount(new BigDecimal("10.00"))
                .currency(CurrencyRecord.builder().symbol("ARS").build())
                .isPaid(false)
                .build()

        userService.getMe() >> UserMe.builder()
                .id(1L)
                .email("user@test.com")
                .givenName("User")
                .userType("PERSONAL")
                .metadata(UserMe.Metadata.builder().isFirstLogin(false).hasSeenTour(true).userRole([]).build())
                .build()
        workspaceContextService.getActiveWritableWorkspaceId() >> 7L
        currencyAddService.findBySymbol("ARS") >> currency
        subscriptionRepository.save(_ as Subscription) >> { args -> args[0] as Subscription }

        when:
        service.save(dto)

        then:
        1 * workspaceCurrencyService.ensureCurrencyInWorkspace(7L, currency)
    }

    def "paySubscriptionById - should publish SubscriptionPaidEvent and save"() {
        given:
        def subscription = buildSubscription(1L)
        subscriptionRepository.findById(10L) >> Optional.of(subscription)
        subscriptionRepository.save(subscription) >> subscription

        when:
        service.paySubscriptionById(10L)

        then:
        1 * eventPublisher.publishEvent(_ as SubscriptionPaidEvent) >> { List args ->
            def event = args[0] as SubscriptionPaidEvent
            assert event.amount() == new BigDecimal("10.00")
            assert event.currencySymbol() == "ARS"
            assert event.description() == "Servicio Pagado Netflix"
        }
        1 * subscriptionRepository.save(subscription) >> subscription
    }

    def "paySubscriptionById - should throw EntityNotFoundException when subscription does not exist"() {
        given:
        subscriptionRepository.findById(999L) >> Optional.empty()

        when:
        service.paySubscriptionById(999L)

        then:
        thrown(EntityNotFoundException)
        0 * eventPublisher.publishEvent(_ as SubscriptionPaidEvent)
        0 * notificationService.publish(_ as Long, _ as String, _ as String, _ as NotificationSeverity)
    }

    def "paySubscriptionById - should publish a SUCCESS notification with service name and amount"() {
        given:
        def subscription = buildSubscription(1L)
        subscriptionRepository.findById(10L) >> Optional.of(subscription)
        subscriptionRepository.save(subscription) >> subscription

        when:
        service.paySubscriptionById(10L)

        then:
        1 * notificationService.publish(1L, "Servicio pagado", "Netflix — \$10.00", NotificationSeverity.SUCCESS)
    }

    def "paySubscriptionById - should set payment date to today UTC"() {
        given:
        def subscription = buildSubscription(1L, null)
        subscriptionRepository.findById(1L) >> Optional.of(subscription)
        subscriptionRepository.save(subscription) >> subscription

        when:
        service.paySubscriptionById(1L)

        then:
        1 * eventPublisher.publishEvent(_ as SubscriptionPaidEvent) >> { List args ->
            def event = args[0] as SubscriptionPaidEvent
            assert event.paymentDate() == LocalDate.now(ZoneOffset.UTC)
        }
    }

    def "updateSubscription - should save subscription when called"() {
        given:
        def subscription = buildSubscription(2L)
        def dto = UpdateSubscriptionRecord.builder().amount(new BigDecimal("15.00")).description("Netflix HD").build()
        subscriptionRepository.findById(20L) >> Optional.of(subscription)
        subscriptionRepository.save(subscription) >> subscription

        when:
        service.updateSubscription(20L, dto)

        then:
        1 * subscriptionRepository.save(subscription) >> subscription
    }

    def "updateSubscription - should throw EntityNotFoundException when subscription does not exist"() {
        given:
        subscriptionRepository.findById(999L) >> Optional.empty()

        when:
        service.updateSubscription(999L, UpdateSubscriptionRecord.builder().build())

        then:
        thrown(EntityNotFoundException)
        0 * subscriptionRepository.save(_ as Subscription)
    }

    def "updateSubscription - should publish SubscriptionMovementSyncEvent when subscription isPaid"() {
        given:
        def now = LocalDate.now(ZoneOffset.UTC)
        def subscription = buildSubscription(5L, now)
        def dto = UpdateSubscriptionRecord.builder().amount(new BigDecimal("20.00")).description("Netflix HD").build()

        subscriptionRepository.findById(50L) >> Optional.of(subscription)
        subscriptionRepository.save(subscription) >> subscription

        when:
        service.updateSubscription(50L, dto)

        then:
        1 * eventPublisher.publishEvent(_ as SubscriptionMovementSyncEvent) >> { List args ->
            def event = args[0] as SubscriptionMovementSyncEvent
            assert event.oldDescription() == "Netflix"
            assert event.workspaceId() == 5L
            assert event.year() == now.year
            assert event.month() == now.monthValue
            assert event.newAmount() == new BigDecimal("20.00")
            assert event.newDescription() == "Netflix HD"
        }
    }

    def "updateSubscription - should not publish sync event when subscription is not paid"() {
        given:
        def subscription = buildSubscription(5L, null)
        def dto = UpdateSubscriptionRecord.builder().amount(new BigDecimal("20.00")).build()

        subscriptionRepository.findById(50L) >> Optional.of(subscription)
        subscriptionRepository.save(subscription) >> subscription

        when:
        service.updateSubscription(50L, dto)

        then:
        0 * eventPublisher.publishEvent(_ as SubscriptionMovementSyncEvent)
    }

    def "deleteSubscription - should delete and publish websocket event"() {
        given:
        def subscription = buildSubscription(3L)
        subscriptionRepository.findByIdWithCurrency(30L) >> Optional.of(subscription)

        when:
        service.deleteSubscription(30L)

        then:
        1 * subscriptionRepository.delete(subscription)
        1 * eventPublisher.publishEvent(_ as ServiceDeletedEvent)
    }

    def "deleteSubscription - should throw EntityNotFoundException when subscription does not exist"() {
        given:
        subscriptionRepository.findByIdWithCurrency(999L) >> Optional.empty()

        when:
        service.deleteSubscription(999L)

        then:
        thrown(EntityNotFoundException)
        0 * subscriptionRepository.delete(_ as Subscription)
    }
}
