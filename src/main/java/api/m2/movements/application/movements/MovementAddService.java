package api.m2.movements.application.movements;

import api.m2.movements.domain.movements.Movement;
import api.m2.movements.dto.movements.MovementItemDto;
import api.m2.movements.dto.movements.MovementRecord;
import api.m2.movements.dto.movements.MovementToAdd;
import api.m2.movements.domain.movements.MovementRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class MovementAddService {

    private final MovementRepository movementRepository;
    private final MovementFactory movementFactory;
    private final MovementPersister movementPersister;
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
        return this.saveAndLog(movement, dto);
    }

    @Transactional
    public List<MovementRecord> saveMovements(List<@Valid MovementToAdd> list) {
        return list.stream().map(this::saveMovement).toList();
    }

    @Transactional
    public MovementRecord saveMovement(MovementToAdd dto, Long workspaceId, Long ownerId) {
        return this.saveAndLog(movementFactory.create(dto, workspaceId, ownerId), dto);
    }

    private MovementRecord saveAndLog(Movement movement, MovementToAdd dto) {
        var movementRecord = movementPersister.persistAndPublish(movement, dto, this::enrich);

        log.info("Movimiento guardado: id={}, type={}", movementRecord.id(), dto.type());
        return movementRecord;
    }

    private MovementRecord enrich(Movement movement, List<MovementItemDto> items) {
        var context = assembler.contextFor(movement.getWorkspaceId(), List.of(movement));
        return assembler.assemble(movement, context, items);
    }
}
