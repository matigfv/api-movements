package api.movements.application.movements;

import api.movements.domain.movements.Movement;
import api.movements.event.movements.MovementAction;
import api.movements.event.movements.MovementChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MovementChangePublisher {

    private final MovementRecordAssembler assembler;
    private final MovementItemService movementItemService;
    private final ApplicationEventPublisher eventPublisher;

    public void publish(MovementAction action, Movement movement) {
        var context = assembler.contextWithoutIdentity(movement.getWorkspaceId());
        var record = assembler.assemble(movement, context, movementItemService.getItems(movement.getId()));
        eventPublisher.publishEvent(MovementChangedEvent.builder().action(action).movement(record).build());
    }
}
