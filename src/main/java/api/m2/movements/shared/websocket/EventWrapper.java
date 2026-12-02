package api.m2.movements.shared.websocket;

import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import lombok.Builder;

@RegisterReflectionForBinding
@Builder
public record EventWrapper<T>(EventType eventType, T message) {
}
