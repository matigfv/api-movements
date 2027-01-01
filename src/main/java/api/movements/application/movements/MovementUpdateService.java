package api.movements.application.movements;

import api.movements.shared.membership.RequiresMembership;
import api.movements.shared.membership.MembershipDomain;
import api.movements.shared.exception.EntityNotFoundException;
import api.movements.dto.movements.MovementToUpdate;
import api.movements.event.movements.MovementAction;
import api.movements.domain.movements.MovementRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class MovementUpdateService {

    private final MovementRepository movementRepository;
    private final MovementMapper movementMapper;
    private final MovementFactory movementFactory;
    private final MovementItemService movementItemService;
    private final MovementChangePublisher changePublisher;

    @Transactional
    @RequiresMembership(domain = MembershipDomain.MOVEMENT, idParamIndex = 1)
    public void updateMovement(@Valid MovementToUpdate dto, Long id) {
        var movement = movementRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Expense not found with id: " + id));

        movementMapper.updateMovement(dto, movement);
        movementFactory.applyUpdates(dto, movement);
        movementRepository.save(movement);
        if (dto.items() != null) {
            movementItemService.replaceItems(id, dto.items());
        }

        movementRepository.flush();
        changePublisher.publish(MovementAction.UPDATED, movement);

        log.info("Movimiento actualizado: id={}", id);
    }
}
