package api.m2.movements.infrastructure.movements.datasource.jpa;

import api.m2.movements.domain.movements.ItemPriceRowProjection;
import api.m2.movements.domain.movements.MovementItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MovementItemJpaRepository extends JpaRepository<MovementItem, Long> {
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

    @Query("""
            SELECT MAX(d.description)
            FROM (
                SELECT i.description AS description, m.date AS date
                FROM MovementItem i
                JOIN Movement m ON m.id = i.movementId
                WHERE m.workspaceId = :workspaceId
                UNION ALL
                SELECT mv.description AS description, mv.date AS date
                FROM Movement mv
                WHERE mv.workspaceId = :workspaceId
            ) d
            GROUP BY LOWER(d.description)
            ORDER BY MAX(d.date) DESC
            """)
    List<String> findDistinctDescriptions(@Param("workspaceId") Long workspaceId, Pageable pageable);
}
