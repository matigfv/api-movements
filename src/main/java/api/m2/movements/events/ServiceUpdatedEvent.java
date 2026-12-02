package api.m2.movements.events;

import lombok.Builder;
import api.m2.movements.records.services.SubscriptionRecord;

@Builder
public record ServiceUpdatedEvent(SubscriptionRecord subscription) {
}
