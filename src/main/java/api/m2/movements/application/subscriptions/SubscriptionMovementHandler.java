package api.m2.movements.application.subscriptions;

import api.m2.movements.domain.banks.Bank;
import api.m2.movements.domain.category.DefaultCategory;
import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.dto.category.CategoryUpdateRecord;
import api.m2.movements.dto.movements.MovementToAdd;
import api.m2.movements.event.subscriptions.SubscriptionMovementSyncEvent;
import api.m2.movements.event.subscriptions.SubscriptionPaidEvent;
import api.m2.movements.application.category.CategoryAddService;
import api.m2.movements.application.movements.MovementAddService;
import api.m2.movements.application.movements.SyncMovementsService;
import api.m2.movements.application.settings.UserSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SubscriptionMovementHandler {

    private final MovementAddService movementAddService;
    private final CategoryAddService categoryAddService;
    private final UserSettingService userSettingService;
    private final SyncMovementsService syncMovementsService;

    @EventListener
    @Transactional
    public void onSubscriptionPaid(SubscriptionPaidEvent event) {
        var category = categoryAddService
                .findCategoryByDescription(DefaultCategory.SERVICIOS.getDescription());

        String defaultBank = userSettingService.getDefaultBank(event.ownerId())
                .map(Bank::getDescription)
                .orElse(null);

        var dto = MovementToAdd.builder()
                .amount(event.amount())
                .date(event.paymentDate())
                .description(event.description())
                .categories(List.of(CategoryUpdateRecord.builder().description(category.description()).build()))
                .type(MovementType.DEBITO.name())
                .currency(event.currencySymbol())
                .cuotaActual(0)
                .cuotasTotales(0)
                .bank(defaultBank)
                .build();

        movementAddService.saveMovement(dto, event.workspaceId(), event.ownerId());
    }

    @EventListener
    @Transactional
    public void onSubscriptionMovementSync(SubscriptionMovementSyncEvent event) {
        syncMovementsService.syncSubscriptionMovement(event);
    }
}
