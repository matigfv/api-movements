package api.movements.event.subscriptions;

import lombok.Builder;
import api.movements.dto.subscriptions.SubscriptionRecord;

@Builder
public record ServiceDeletedEvent(SubscriptionRecord subscription) {
}
