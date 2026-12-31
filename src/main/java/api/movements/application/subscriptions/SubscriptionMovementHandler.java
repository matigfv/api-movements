package api.movements.application.subscriptions;

import api.movements.domain.banks.Bank;
import api.movements.domain.category.DefaultCategory;
import api.movements.domain.movements.MovementType;
import api.movements.dto.category.CategoryUpdateRecord;
import api.movements.dto.movements.MovementToAdd;
import api.movements.event.subscriptions.SubscriptionMovementSyncEvent;
import api.movements.event.subscriptions.SubscriptionPaidEvent;
import api.movements.application.category.CategoryAddService;
import api.movements.application.movements.MovementAddService;
import api.movements.application.movements.SyncMovementsService;
import api.movements.application.settings.UserSettingService;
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
