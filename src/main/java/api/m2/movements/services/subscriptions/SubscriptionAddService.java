package api.m2.movements.services.subscriptions;

import api.m2.movements.annotations.RequiresMembership;
import api.m2.movements.entities.movements.Subscription;
import api.m2.movements.enums.MembershipDomain;
import api.m2.movements.enums.NotificationSeverity;
import api.m2.movements.exceptions.EntityNotFoundException;
import api.m2.movements.mappers.SubscriptionMapper;
import api.m2.movements.events.ServiceAddedEvent;
import api.m2.movements.events.ServiceDeletedEvent;
import api.m2.movements.events.ServicePaidEvent;
import api.m2.movements.events.ServiceUpdatedEvent;
import api.m2.movements.records.services.SubscriptionRecord;
import api.m2.movements.records.services.SubscriptionToAdd;
import api.m2.movements.records.services.UpdateSubscriptionRecord;
import api.m2.movements.events.SubscriptionMovementSyncEvent;
import api.m2.movements.events.SubscriptionPaidEvent;
import api.m2.movements.repositories.SubscriptionRepository;
import api.m2.movements.services.currencies.CurrencyAddService;
import api.m2.movements.services.currencies.WorkspaceCurrencyService;
import api.m2.movements.services.notifications.NotificationService;
import api.m2.movements.services.user.UserService;
import api.m2.movements.services.workspaces.WorkspaceContextService;
import api.m2.movements.services.workspaces.WorkspaceQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class SubscriptionAddService {

    private final SubscriptionMapper subscriptionMapper;
    private final SubscriptionRepository subscriptionRepository;
    private final CurrencyAddService currencyAddService;
    private final WorkspaceCurrencyService workspaceCurrencyService;
    private final UserService userService;
    private final WorkspaceContextService workspaceContextService;
    private final WorkspaceQueryService workspaceQueryService;
    private final ApplicationEventPublisher eventPublisher;
    private final NotificationService notificationService;

    @Transactional
    public void save(SubscriptionToAdd subscriptionToAdd) {
        var userId = userService.getMe().id();
        var workspaceId = workspaceContextService.getActiveWritableWorkspaceId();
        var subscription = subscriptionMapper.toEntity(subscriptionToAdd, currencyAddService);
        subscription.setOwnerId(userId);
        subscription.setWorkspaceId(workspaceId);
        workspaceCurrencyService.ensureCurrencyInWorkspace(workspaceId, subscription.getCurrency());

        if (subscription.getIsPaid()) {
            this.publishPaidEvent(subscription);
        }

        eventPublisher.publishEvent(ServiceAddedEvent.builder()
                .subscription(this.enrich(subscriptionRepository.save(subscription)))
                .build());
    }

    @Transactional
    @RequiresMembership(domain = MembershipDomain.SUBSCRIPTION)
    public void paySubscriptionById(Long id) {
        var subscription = subscriptionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Servicio no encontrado"));

        subscription.setLastPayment(LocalDate.now(ZoneOffset.UTC));
        this.publishPaidEvent(subscription);

        var dto = this.enrich(subscriptionRepository.save(subscription));
        eventPublisher.publishEvent(ServicePaidEvent.builder().subscription(dto).build());
        notificationService.publish(subscription.getWorkspaceId(), "Servicio pagado",
                subscription.getDescription() + " — $" + subscription.getAmount(), NotificationSeverity.SUCCESS);
    }

    @Transactional
    @RequiresMembership(domain = MembershipDomain.SUBSCRIPTION)
    public void updateSubscription(Long id, UpdateSubscriptionRecord updateSubscription) {
        var subscription = subscriptionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Servicio no encontrado"));

        this.publishSyncEventIfPaid(subscription, updateSubscription);

        subscriptionMapper.updateMovement(updateSubscription, subscription);
        subscription.setLastPayment(updateSubscription.lastPayment());

        var dto = this.enrich(subscriptionRepository.save(subscription));
        eventPublisher.publishEvent(ServiceUpdatedEvent.builder().subscription(dto).build());
    }

    @Transactional
    @RequiresMembership(domain = MembershipDomain.SUBSCRIPTION)
    public void deleteSubscription(Long id) {
        var subscription = subscriptionRepository.findByIdWithCurrency(id)
                .orElseThrow(() -> new EntityNotFoundException("Entidad no encontrada"));

        subscriptionRepository.delete(subscription);
        var dto = this.enrich(subscription);
        eventPublisher.publishEvent(ServiceDeletedEvent.builder().subscription(dto).build());
    }

    private void publishPaidEvent(Subscription subscription) {
        eventPublisher.publishEvent(SubscriptionPaidEvent.builder()
                .amount(subscription.getAmount())
                .paymentDate(Optional.ofNullable(subscription.getLastPayment())
                        .orElseGet(() -> LocalDate.now(ZoneOffset.UTC)))
                .description("Servicio Pagado " + subscription.getDescription())
                .currencySymbol(subscription.getCurrency().getSymbol())
                .ownerId(subscription.getOwnerId())
                .workspaceId(subscription.getWorkspaceId())
                .build());
    }

    private void publishSyncEventIfPaid(Subscription subscription, UpdateSubscriptionRecord update) {
        if (!subscription.getIsPaid()) {
            return;
        }
        var oldLastPayment = subscription.getLastPayment();
        eventPublisher.publishEvent(SubscriptionMovementSyncEvent.builder()
                .oldDescription(subscription.getDescription())
                .workspaceId(subscription.getWorkspaceId())
                .year(oldLastPayment.getYear())
                .month(oldLastPayment.getMonthValue())
                .newAmount(update.amount())
                .newDescription(update.description())
                .newDate(update.lastPayment())
                .build());
    }

    private SubscriptionRecord enrich(Subscription subscription) {
        var workspaceName = workspaceQueryService.findWorkspaceNameById(subscription.getWorkspaceId());
        var ownerName = userService.getUserNamesByIds(List.of(subscription.getOwnerId()))
                .get(subscription.getOwnerId());
        return subscriptionMapper.toRecord(subscription, workspaceName, ownerName);
    }
}
