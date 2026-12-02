package api.m2.movements.application.subscriptions;

import api.m2.movements.domain.subscriptions.Subscription;
import api.m2.movements.dto.subscriptions.SubscriptionRecord;
import api.m2.movements.infrastructure.subscriptions.SubscriptionRepository;
import api.m2.movements.application.identity.UserService;
import api.m2.movements.application.identity.WorkspaceContextService;
import api.m2.movements.application.identity.WorkspaceQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class SubscriptionQueryService {
    private final SubscriptionMapper subscriptionMapper;
    private final SubscriptionRepository subscriptionRepository;
    private final WorkspaceContextService workspaceContextService;
    private final WorkspaceQueryService workspaceQueryService;
    private final UserService userService;

    @Transactional(readOnly = true)
    public List<SubscriptionRecord> getSubscriptionsBy(List<String> currencySymbol, LocalDate lastPayment) {
        var workspaceId = workspaceContextService.getActiveWorkspaceId();
        var subscriptions = subscriptionRepository.findByWorkspaceAndCurrencyAndLastPayment(
                workspaceId, currencySymbol, lastPayment);

        return this.toRecords(subscriptions, workspaceId);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionRecord> getUnpaidForMonth(int year, int month) {
        var workspaceId = workspaceContextService.getActiveWorkspaceId();
        var subscriptions = subscriptionRepository.findUnpaidByWorkspaceAndMonth(workspaceId, year, month);

        return this.toRecords(subscriptions, workspaceId);
    }

    private List<SubscriptionRecord> toRecords(List<Subscription> subscriptions, Long workspaceId) {
        if (subscriptions.isEmpty()) {
            return List.of();
        }

        var workspaceName = workspaceQueryService.findWorkspaceNameById(workspaceId);
        var ownerIds = subscriptions.stream().map(Subscription::getOwnerId).distinct().toList();
        var ownerNamesById = userService.getUserNamesByIds(ownerIds);

        return subscriptions.stream()
                .map(subscription -> subscriptionMapper.toRecord(
                        subscription, workspaceName, ownerNamesById.get(subscription.getOwnerId())))
                .toList();
    }
}
