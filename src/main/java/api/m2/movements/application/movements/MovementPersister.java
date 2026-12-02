package api.m2.movements.application.movements;

import api.m2.movements.domain.movements.Movement;
import api.m2.movements.dto.movements.MovementItemDto;
import api.m2.movements.dto.movements.MovementRecord;
import api.m2.movements.dto.movements.MovementToAdd;
import api.m2.movements.infrastructure.movements.MovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.BiFunction;

@Component
@RequiredArgsConstructor
public class MovementPersister {

    private final MovementRepository movementRepository;
    private final MovementItemService movementItemService;
    private final ApplicationEventPublisher eventPublisher;

    public MovementRecord persistAndPublish(Movement movement, MovementToAdd dto,
                                            BiFunction<Movement, List<MovementItemDto>, MovementRecord> enricher) {
        var saved = movementRepository.save(movement);
        movementItemService.replaceItems(saved.getId(), dto.items());
        var movementRecord = enricher.apply(saved, movementItemService.getItems(saved.getId()));

        eventPublisher.publishEvent(movementRecord);
        return movementRecord;
    }
}
