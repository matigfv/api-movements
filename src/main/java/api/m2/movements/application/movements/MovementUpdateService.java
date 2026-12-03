package api.m2.movements.application.movements;

import api.m2.movements.domain.category.WorkspaceCategory;
import api.m2.movements.shared.membership.RequiresMembership;
import api.m2.movements.domain.movements.Movement;
import api.m2.movements.domain.category.DefaultCategory;
import api.m2.movements.shared.membership.MembershipDomain;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.event.category.CategoryCorrectedEvent;
import api.m2.movements.dto.movements.MovementToUpdate;
import api.m2.movements.domain.movements.MovementRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class MovementUpdateService {

    private final MovementRepository movementRepository;
    private final MovementMapper movementMapper;
    private final MovementFactory movementFactory;
    private final MovementItemService movementItemService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    @RequiresMembership(domain = MembershipDomain.MOVEMENT, idParamIndex = 1)
    public void updateMovement(@Valid MovementToUpdate dto, Long id) {
        var movement = movementRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Expense not found with id: " + id));

        var previousCategoryIds = this.categoryIds(movement);
        movementMapper.updateMovement(dto, movement);
        movementFactory.applyUpdates(dto, movement);
        movementRepository.save(movement);
        this.publishCategoryCorrection(dto, movement, previousCategoryIds);
        if (dto.items() != null) {
            movementItemService.replaceItems(id, dto.items());
        }

        log.info("Movimiento actualizado: id={}", id);
    }

    private void publishCategoryCorrection(MovementToUpdate dto, Movement movement, Set<Long> previousCategoryIds) {
        if (dto.categories() == null || previousCategoryIds.equals(this.categoryIds(movement))) {
            return;
        }
        var real = movement.getCategories().stream()
                .filter(category -> !DefaultCategory.SIN_CATEGORIA.getDescription().equals(category.getDescription()))
                .toList();
        if (real.size() == 1) {
            eventPublisher.publishEvent(CategoryCorrectedEvent.builder()
                    .workspaceId(movement.getWorkspaceId())
                    .movementDescription(movement.getDescription())
                    .categoryId(real.getFirst().getId())
                    .build());
        }
    }

    private Set<Long> categoryIds(Movement movement) {
        return movement.getCategories().stream().map(WorkspaceCategory::getId).collect(Collectors.toSet());
    }
}
