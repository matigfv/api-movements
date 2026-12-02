package api.m2.movements.application.movements;

import api.m2.movements.shared.membership.RequiresMembership;
import api.m2.movements.domain.movements.Movement;
import api.m2.movements.shared.membership.MembershipDomain;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.event.movements.MovementDeletedEvent;
import api.m2.movements.infrastructure.movements.MovementRepository;
import api.m2.movements.application.identity.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class MovementDeleteService {

    private final MovementRepository movementRepository;
    private final MovementItemService movementItemService;
    private final ApplicationEventPublisher eventPublisher;
    private final UserService userService;

    @Transactional
    @RequiresMembership(domain = MembershipDomain.MOVEMENT)
    public void deleteMovement(Long id) {
        var movement = movementRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Movimiento con Id" + id + " no existe"));

        Long workspaceId = movement.getWorkspaceId();
        movementItemService.replaceItems(id, null);
        movementRepository.deleteById(id);
        eventPublisher.publishEvent(MovementDeletedEvent.builder().movementId(id).workspaceId(workspaceId).build());

        log.info("Movimiento eliminado correctamente: id={}", id);
    }

    @Transactional
    public int deleteAllMovementsOfCurrentUser() {
        var ownerId = userService.getMe().id();
        var movements = movementRepository.findAllByOwnerId(ownerId);
        if (movements.isEmpty()) {
            return 0;
        }

        movementItemService.deleteItemsOf(movements.stream().map(Movement::getId).toList());
        movementRepository.deleteAll(movements);
        movements.forEach(movement ->
                eventPublisher.publishEvent(MovementDeletedEvent.builder()
                        .movementId(movement.getId())
                        .workspaceId(movement.getWorkspaceId())
                        .build()));

        log.info("Movimientos eliminados del usuario: ownerId={}, total={}", ownerId, movements.size());
        return movements.size();
    }
}
