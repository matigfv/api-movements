package api.m2.movements.unit.services

import api.m2.movements.domain.subscriptions.Subscription
import api.m2.movements.domain.notifications.NotificationSeverity
import api.m2.movements.infrastructure.subscriptions.SubscriptionRepository
import api.m2.movements.application.notifications.NotificationService
import api.m2.movements.application.subscriptions.SubscriptionOverdueJob
import spock.lang.Requires
import spock.lang.Specification

import java.time.LocalDate

class SubscriptionOverdueJobTest extends Specification {

    SubscriptionRepository subscriptionRepository = Mock(SubscriptionRepository)
    NotificationService notificationService = Mock(NotificationService)

    SubscriptionOverdueJob job

    def setup() {
        job = new SubscriptionOverdueJob(subscriptionRepository, notificationService)
    }

    @Requires({ LocalDate.now().dayOfMonth < 3 })
    def "notifyOverdueSubscriptions - should not query when it is still within the grace period"() {
        when:
        job.notifyOverdueSubscriptions()

        then:
        0 * subscriptionRepository.findOverdueUnpaidAndUnnotified(_ as int, _ as int)
    }

    @Requires({ LocalDate.now().dayOfMonth >= 3 })
    def "notifyOverdueSubscriptions - should publish an ERROR notification and mark the subscription notified"() {
        given:
        def today = LocalDate.now()
        def subscription = Subscription.builder().id(1L).description("Alquiler").workspaceId(5L).build()
        subscriptionRepository.findOverdueUnpaidAndUnnotified(today.year, today.monthValue) >> [subscription]

        when:
        job.notifyOverdueSubscriptions()

        then:
        1 * notificationService.publish(5L, "Alquiler sin pagar",
                "Alquiler — vence hace ${today.dayOfMonth} días", NotificationSeverity.ERROR)
        1 * subscriptionRepository.save({ Subscription s ->
            s.overdueNotifiedYear == today.year && s.overdueNotifiedMonth == today.monthValue
        })
    }

    @Requires({ LocalDate.now().dayOfMonth >= 3 })
    def "notifyOverdueSubscriptions - should not notify when there are no candidates"() {
        given:
        def today = LocalDate.now()
        subscriptionRepository.findOverdueUnpaidAndUnnotified(today.year, today.monthValue) >> []

        when:
        job.notifyOverdueSubscriptions()

        then:
        0 * notificationService.publish(_ as Long, _ as String, _ as String, _ as NotificationSeverity)
        0 * subscriptionRepository.save(_ as Subscription)
    }
}
