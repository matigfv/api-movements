package api.m2.movements.event.subscriptions;

import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDate;

@Builder
public record SubscriptionMovementSyncEvent(
        String oldDescription,
        Long workspaceId,
        int year,
        int month,
        BigDecimal newAmount,
        String newDescription,
        LocalDate newDate) {
}
