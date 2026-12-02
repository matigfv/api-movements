package api.m2.movements.records.events;

import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import api.m2.movements.enums.EventType;
import lombok.Builder;

@RegisterReflectionForBinding
@Builder
public record EventWrapper<T>(EventType eventType, T message) {
}
