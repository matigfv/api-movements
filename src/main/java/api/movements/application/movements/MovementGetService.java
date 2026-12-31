package api.movements.application.movements;

import api.movements.domain.movements.Movement;
import api.movements.dto.movements.MovementRecord;
import api.movements.dto.movements.MovementSearchFilterRecord;
import api.movements.domain.movements.MovementRepository;
import api.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class MovementGetService {
    private final MovementRepository movementRepository;
    private final MovementMapper movementMapper;
    private final MovementSearchMapper movementSearchMapper;
    private final WorkspaceContextService workspaceContextService;
    private final MovementItemService movementItemService;
    private final MovementRecordAssembler assembler;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Page<@NonNull MovementRecord> getExpensesBy(MovementSearchFilterRecord filter, Pageable page) {
        var workspaceId = workspaceContextService.getActiveWorkspaceId();

        Page<Movement> movements = movementRepository.getExpenseBy(List.of(workspaceId), movementSearchMapper.toCriteria(filter, clock), page);

        if (movements.isEmpty()) {
            return movements.map(movementMapper::toRecord);
        }

        movementRepository.findByIdInFetchingCategories(
                movements.getContent().stream().map(Movement::getId).toList());

        var context = assembler.contextFor(workspaceId, movements.getContent());
        var itemsByMovement = movementItemService.getItemsByMovementIds(
                movements.getContent().stream().map(Movement::getId).toList());

        return movements.map(movement -> assembler.assemble(
                movement, context, itemsByMovement.getOrDefault(movement.getId(), List.of())));
    }
}
