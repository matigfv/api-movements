package api.m2.movements.domain.movements;

import org.springframework.data.domain.Pageable;

import java.util.List;

public interface MovementItemRepository {

    void deleteByMovementId(Long movementId);

    void deleteByMovementIdIn(List<Long> movementIds);

    List<MovementItem> findByMovementIdInOrderByIdAsc(List<Long> movementIds);

    List<MovementItem> findByMovementIdOrderByIdAsc(Long movementId);

    List<String> findDistinctDescriptions(Long workspaceId, Pageable pageable);

    List<ItemPriceRowProjection> findPriceRowsByDescription(Long workspaceId, String description);

    List<MovementItem> saveAll(Iterable<MovementItem> entities);
}
