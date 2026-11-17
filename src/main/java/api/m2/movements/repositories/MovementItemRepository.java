package api.m2.movements.repositories;

import api.m2.movements.entities.movements.MovementItem;
import api.m2.movements.projections.ItemPriceRowProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MovementItemRepository extends JpaRepository<MovementItem, Long> {
    List<MovementItem> findByMovementIdOrderByIdAsc(Long movementId);

    List<MovementItem> findByMovementIdInOrderByIdAsc(List<Long> movementIds);

    void deleteByMovementId(Long movementId);

    void deleteByMovementIdIn(List<Long> movementIds);

    @Query("""
            SELECT m.date AS purchaseDate, i.unit AS unit, i.quantity AS quantity, i.price AS price,
                   c.symbol AS currency
            FROM MovementItem i
            JOIN Movement m ON m.id = i.movementId
            JOIN m.currency c
            WHERE m.workspaceId = :workspaceId
              AND LOWER(i.description) = LOWER(:description)
            ORDER BY m.date ASC, i.id ASC
            """)
    List<ItemPriceRowProjection> findPriceRowsByDescription(@Param("workspaceId") Long workspaceId,
                                                            @Param("description") String description);

    // MAX(description) elige una grafía por producto ("Papa" vs "papa"); el más reciente primero.
    @Query("""
            SELECT MAX(i.description)
            FROM MovementItem i
            JOIN Movement m ON m.id = i.movementId
            WHERE m.workspaceId = :workspaceId
            GROUP BY LOWER(i.description)
            ORDER BY MAX(m.date) DESC
            """)
    List<String> findDistinctDescriptions(@Param("workspaceId") Long workspaceId, Pageable pageable);
}
