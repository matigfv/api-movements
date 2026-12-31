package api.movements.event.subscriptions;

import lombok.Builder;
import api.movements.dto.subscriptions.SubscriptionRecord;

@Builder
public record ServiceUpdatedEvent(SubscriptionRecord subscription) {
}
