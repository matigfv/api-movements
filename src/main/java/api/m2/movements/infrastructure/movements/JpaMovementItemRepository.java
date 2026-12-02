package api.m2.movements.infrastructure.movements;

import api.m2.movements.domain.movements.ItemPriceRowProjection;
import api.m2.movements.domain.movements.MovementItem;
import api.m2.movements.domain.movements.MovementItemRepository;
import api.m2.movements.infrastructure.movements.datasource.jpa.MovementItemJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class JpaMovementItemRepository implements MovementItemRepository {

    private final MovementItemJpaRepository jpa;

    @Override
    public void deleteByMovementId(Long movementId) {
        this.jpa.deleteByMovementId(movementId);
    }

    @Override
    public void deleteByMovementIdIn(List<Long> movementIds) {
        this.jpa.deleteByMovementIdIn(movementIds);
    }

    @Override
    public List<MovementItem> findByMovementIdInOrderByIdAsc(List<Long> movementIds) {
        return this.jpa.findByMovementIdInOrderByIdAsc(movementIds);
    }

    @Override
    public List<MovementItem> findByMovementIdOrderByIdAsc(Long movementId) {
        return this.jpa.findByMovementIdOrderByIdAsc(movementId);
    }

    @Override
    public List<String> findDistinctDescriptions(Long workspaceId, Pageable pageable) {
        return this.jpa.findDistinctDescriptions(workspaceId, pageable);
    }

    @Override
    public List<ItemPriceRowProjection> findPriceRowsByDescription(Long workspaceId, String description) {
        return this.jpa.findPriceRowsByDescription(workspaceId, description);
    }

    @Override
    public List<MovementItem> saveAll(Iterable<MovementItem> entities) {
        return this.jpa.saveAll(entities);
    }
}
