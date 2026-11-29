package api.m2.movements.repositories;

import api.m2.movements.entities.movements.Movement;
import api.m2.movements.records.movements.MovementSearchFilterRecord;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface MovementRepository extends JpaRepository<Movement, Long> {
    Optional<Movement> findByWorkspaceIdAndClientId(Long workspaceId, String clientId);

    @Query("""
    SELECT g
    FROM Movement g
    LEFT JOIN FETCH g.currency
    LEFT JOIN FETCH g.bank
    WHERE
    (:#{#accountsId} IS NULL OR g.workspaceId IN :#{#accountsId})
      AND (:#{#filter.currency} IS NULL OR g.currency.symbol IN :#{#filter.currency})
      AND (:#{#filter.bank} IS NULL OR g.bank.description IN :#{#filter.bank})
      AND (:#{#filter.type} IS NULL OR g.type IN :#{#filter.type})
      AND (:#{#filter.categories} IS NULL OR EXISTS (
          SELECT 1 FROM g.categories gc WHERE gc.description IN :#{#filter.categories}
      ))
      AND (:#{#filter.description} IS NULL
          OR LOWER(g.description) LIKE LOWER(CONCAT('%', :#{#filter.description}, '%'))
          OR EXISTS (
              SELECT 1 FROM MovementItem mi
              WHERE mi.movementId = g.id
                AND LOWER(mi.description) LIKE LOWER(CONCAT('%', :#{#filter.description}, '%'))
          ))
      AND (
          (:#{#filter.isLive} = TRUE AND
              FUNCTION('MONTH', g.date) = FUNCTION('MONTH', CURRENT_DATE)
              AND FUNCTION('YEAR', g.date) = FUNCTION('YEAR', CURRENT_DATE)
          )
          OR (:#{#filter.isLive} = FALSE AND
              (:#{#filter.dateFrom} IS NULL OR g.date >= :#{#filter.dateFrom}) AND
              (:#{#filter.dateTO} IS NULL OR g.date <= :#{#filter.dateTO})
          )
          OR (:#{#filter.isLive} IS NULL)
      )
      ORDER BY g.date DESC
""")
    Page<Movement> getExpenseBy(
            @Param("accountsId") List<Long> accountsId,
            @Param("filter") MovementSearchFilterRecord filter,
            Pageable pageable
    );

    @Query("""
    SELECT m FROM Movement m
    WHERE m.description = :description
      AND m.workspaceId = :workspaceId
      AND YEAR(m.date) = :year
      AND MONTH(m.date) = :month
    """)
    Optional<Movement> findByDescriptionAndAccountAndMonth(
            @Param("description") String description,
            @Param("workspaceId") Long workspaceId,
            @Param("year") int year,
            @Param("month") int month
    );

    boolean existsByWorkspaceId(Long workspaceId);

    @Query(value = "SELECT DISTINCT m.workspace_id FROM movements m", nativeQuery = true)
    List<Long> findDistinctWorkspaceIds();

    @Query("""
    SELECT m FROM Movement m
    JOIN m.categories c
    WHERE m.workspaceId = :workspaceId AND c.id = :categoryId
    """)
    List<Movement> findByWorkspaceIdAndCategoryId(@Param("workspaceId") Long workspaceId,
                                                    @Param("categoryId") Long categoryId);

    List<Movement> findAllByExchangeRateIsNull();

    /**
     * Hydrates {@code categories} for exactly the movements in {@code ids}, within the same
     * persistence context as the caller — Hibernate's session identity map means the entities
     * this returns are the very same managed instances the caller already has (from
     * {@link #getExpenseBy}), just with {@code categories} now initialized on them. This is the
     * standard way to fetch-join a {@code @ManyToMany} for a page of results without fetch-joining
     * it directly in the paginated query, which would apply {@code Pageable} in memory instead of
     * in SQL (Hibernate's well-known "firstResult/maxResults specified with collection fetch"
     * problem) — {@code currency}/{@code bank} don't have this issue since they're *-to-one, so
     * those stay fetch-joined directly in {@link #getExpenseBy}.
     */
    @Query("SELECT DISTINCT m FROM Movement m LEFT JOIN FETCH m.categories WHERE m.id IN :ids")
    List<Movement> findByIdInFetchingCategories(@Param("ids") List<Long> ids);

    /**
     * Compras en cuotas (CREDITO) del mes indicado a las que todavía les falta al menos una
     * cuota — usado por {@link api.m2.movements.services.movements.SystemMovementAddService
     * #generateNextCreditInstallments} para clonar cada una con la próxima cuota. Sin paginación,
     * así que fetch-joinear categories (ManyToMany) acá no choca con el problema de
     * firstResult/maxResults que sí aplica en {@link #getExpenseBy}.
     */
    @Query("""
    SELECT DISTINCT m FROM Movement m
    LEFT JOIN FETCH m.categories
    JOIN FETCH m.currency
    LEFT JOIN FETCH m.bank
    WHERE m.type = api.m2.movements.enums.MovementType.CREDITO
      AND m.cuotaActual IS NOT NULL AND m.cuotasTotales IS NOT NULL
      AND m.cuotaActual <> m.cuotasTotales
      AND YEAR(m.date) = :year AND MONTH(m.date) = :month
    """)
    List<Movement> findCreditoMovementsWithPendingInstallments(@Param("year") int year, @Param("month") int month);

    /**
     * Cuotas de crédito con fecha en {@code [from, to)} — lo que ya existe del mes que el cron de
     * cuotas va a generar, para que volver a correrlo no duplique ({@code GeneratedLedger}).
     */
    @Query("""
    SELECT m FROM Movement m
    JOIN FETCH m.currency
    WHERE m.type = api.m2.movements.enums.MovementType.CREDITO
      AND m.cuotaActual IS NOT NULL AND m.cuotasTotales IS NOT NULL
      AND m.date >= :from AND m.date < :to
    """)
    List<Movement> findCreditoInstallmentsBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * Ingresos de un usuario con esa descripción y fecha en {@code [from, to)} — los ya
     * generados por el cron de ingresos recurrentes en el período.
     */
    @Query("""
    SELECT m FROM Movement m
    JOIN FETCH m.currency
    LEFT JOIN FETCH m.bank
    WHERE m.type = api.m2.movements.enums.MovementType.INGRESO
      AND m.ownerId = :ownerId AND m.description = :description
      AND m.date >= :from AND m.date < :to
    """)
    List<Movement> findIncomesByOwnerAndDescriptionBetween(@Param("ownerId") Long ownerId,
                                                           @Param("description") String description,
                                                           @Param("from") LocalDate from,
                                                           @Param("to") LocalDate to);

    List<Movement> findByWorkspaceIdAndDateBetween(Long workspaceId, LocalDate from, LocalDate to);

    @Query("""
    SELECT DISTINCT m FROM Movement m JOIN m.categories c
    WHERE m.workspaceId = :workspaceId AND c.description = :categoryDescription
    """)
    List<Movement> findByWorkspaceIdAndCategoryDescription(@Param("workspaceId") Long workspaceId,
                                                          @Param("categoryDescription") String categoryDescription);

    @Query("SELECT DISTINCT m FROM Movement m LEFT JOIN FETCH m.categories WHERE m.workspaceId = :workspaceId")
    List<Movement> findByWorkspaceIdWithCategories(@Param("workspaceId") Long workspaceId);

    List<Movement> findAllByOwnerId(Long ownerId);
}
