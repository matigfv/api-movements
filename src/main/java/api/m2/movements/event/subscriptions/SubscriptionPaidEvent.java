package api.m2.movements.event.subscriptions;

import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDate;

@Builder
public record SubscriptionPaidEvent(
        BigDecimal amount,
        LocalDate paymentDate,
        String description,
        String currencySymbol,
        Long ownerId,
        Long workspaceId) {
}
