package api.m2.movements.event.subscriptions;

import lombok.Builder;
import api.m2.movements.dto.subscriptions.SubscriptionRecord;

@Builder
public record ServiceUpdatedEvent(SubscriptionRecord subscription) {
}
