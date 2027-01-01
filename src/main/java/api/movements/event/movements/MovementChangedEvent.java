package api.movements.event.movements;

import api.movements.dto.movements.MovementRecord;
import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

@RegisterReflectionForBinding
@Builder
public record MovementChangedEvent(MovementAction action, MovementRecord movement) {
}
