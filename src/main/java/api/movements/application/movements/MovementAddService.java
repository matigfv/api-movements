package api.movements.application.movements;

import api.movements.domain.movements.Movement;
import api.movements.domain.movements.MovementRepository;
import api.movements.dto.movements.MovementItemDto;
import api.movements.dto.movements.MovementRecord;
import api.movements.dto.movements.MovementToAdd;
import api.movements.event.movements.MovementAction;
import api.movements.event.movements.MovementChangedEvent;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.BiFunction;

@Service
@Slf4j
@RequiredArgsConstructor
public class MovementAddService {

    private final MovementRepository movementRepository;
    private final MovementFactory movementFactory;
    private final MovementItemService movementItemService;
    private final ApplicationEventPublisher eventPublisher;
    private final MovementRecordAssembler assembler;

    @Transactional
    public MovementRecord saveMovement(@Valid MovementToAdd dto) {
        var movement = movementFactory.create(dto);
        if (dto.clientId() != null) {
            var existing = movementRepository.findByWorkspaceIdAndClientId(
                    movement.getWorkspaceId(), dto.clientId());
            if (existing.isPresent()) {
                log.info("Alta repetida ignorada: id={}, clientId={}", existing.get().getId(), dto.clientId());
                return this.enrich(existing.get(), List.of());
            }
        }
        return this.persist(movement, dto, this::enrich);
    }

    @Transactional
    public List<MovementRecord> saveMovements(List<@Valid MovementToAdd> list) {
        return list.stream().map(this::saveMovement).toList();
    }

    @Transactional
    public MovementRecord saveMovement(MovementToAdd dto, Long workspaceId, Long ownerId) {
        return this.persist(movementFactory.create(dto, workspaceId, ownerId), dto, this::enrich);
    }

    @Transactional
    public MovementRecord saveSystemMovement(MovementToAdd dto, Long workspaceId, Long ownerId) {
        return this.persist(movementFactory.create(dto, workspaceId, ownerId), dto, this::enrichWithoutIdentity);
    }

    private MovementRecord persist(Movement movement, MovementToAdd dto,
                                   BiFunction<Movement, List<MovementItemDto>, MovementRecord> enricher) {
        var saved = movementRepository.save(movement);
        movementItemService.replaceItems(saved.getId(), dto.items());
        var movementRecord = enricher.apply(saved, movementItemService.getItems(saved.getId()));

        eventPublisher.publishEvent(movementRecord);
        eventPublisher.publishEvent(MovementChangedEvent.builder().action(MovementAction.CREATED).movement(movementRecord).build());
        log.info("Movimiento guardado: id={}, type={}", movementRecord.id(), dto.type());
        return movementRecord;
    }

    private MovementRecord enrich(Movement movement, List<MovementItemDto> items) {
        var context = assembler.contextFor(movement.getWorkspaceId(), List.of(movement));
        return assembler.assemble(movement, context, items);
    }

    private MovementRecord enrichWithoutIdentity(Movement movement, List<MovementItemDto> items) {
        var context = assembler.contextWithoutIdentity(movement.getWorkspaceId());
        return assembler.assemble(movement, context, items);
    }
}
