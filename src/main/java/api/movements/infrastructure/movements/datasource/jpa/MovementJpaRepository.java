package api.movements.infrastructure.movements.datasource.jpa;

import api.movements.domain.movements.Movement;
import api.movements.domain.movements.CreditCycle;
import api.movements.domain.movements.MovementSearchCriteria;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MovementJpaRepository extends JpaRepository<Movement, Long> {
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
          SELECT 1 FROM g.categories gc WHERE gc.category.description IN :#{#filter.categories}
      ))
      AND (:#{#filter.description} IS NULL
          OR LOWER(g.description) LIKE LOWER(CONCAT('%', :#{#filter.description}, '%'))
          OR EXISTS (
              SELECT 1 FROM MovementItem mi
              WHERE mi.movementId = g.id
                AND LOWER(mi.description) LIKE LOWER(CONCAT('%', :#{#filter.description}, '%'))
          ))
      AND (:#{#filter.currentStatement} IS NULL OR :#{#filter.currentStatement} = FALSE OR (
          g.type = api.movements.domain.movements.MovementType.CREDITO AND (
              (g.creditCycle = api.movements.domain.movements.CreditCycle.CLOSING
                  AND g.date >= :#{#filter.closingFrom} AND g.date <= :#{#filter.closingTo})
              OR (g.creditCycle = api.movements.domain.movements.CreditCycle.ONE_MONTH
                  AND g.date >= :#{#filter.monthFrom} AND g.date <= :#{#filter.monthTo})
          )
      ))
      AND (
          :#{#filter.currentStatement} = TRUE
          OR (:#{#filter.isLive} = TRUE AND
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
            @Param("filter") MovementSearchCriteria filter,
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

    List<Movement> findByIdGreaterThanOrderByIdAsc(Long id, Pageable pageable);

    @Query("SELECT DISTINCT m FROM Movement m LEFT JOIN FETCH m.categories WHERE m.id IN :ids")
    List<Movement> findByIdInFetchingCategories(@Param("ids") List<Long> ids);

    @Query("""
    SELECT DISTINCT m FROM Movement m
    LEFT JOIN FETCH m.categories
    JOIN FETCH m.currency
    LEFT JOIN FETCH m.bank
    WHERE m.type = api.movements.domain.movements.MovementType.CREDITO
      AND m.cuotaActual IS NOT NULL AND m.cuotasTotales IS NOT NULL
      AND m.cuotaActual <> m.cuotasTotales
      AND YEAR(m.date) = :year AND MONTH(m.date) = :month
    """)
    List<Movement> findCreditoMovementsWithPendingInstallments(@Param("year") int year, @Param("month") int month);

    @Query("""
    SELECT m FROM Movement m
    JOIN FETCH m.currency
    WHERE m.type = api.movements.domain.movements.MovementType.CREDITO
      AND m.cuotaActual IS NOT NULL AND m.cuotasTotales IS NOT NULL
      AND m.date >= :from AND m.date < :to
    """)
    List<Movement> findCreditoInstallmentsBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
    SELECT m FROM Movement m
    JOIN FETCH m.currency
    LEFT JOIN FETCH m.bank
    WHERE m.type = api.movements.domain.movements.MovementType.INGRESO
      AND m.ownerId = :ownerId AND m.description = :description
      AND m.date >= :from AND m.date < :to
    """)
    List<Movement> findIncomesByOwnerAndDescriptionBetween(@Param("ownerId") Long ownerId,
                                                           @Param("description") String description,
                                                           @Param("from") LocalDate from,
                                                           @Param("to") LocalDate to);

    @Query("""
    SELECT DISTINCT m FROM Movement m JOIN m.categories c
    WHERE m.workspaceId = :workspaceId AND c.category.description = :categoryDescription
    """)
    List<Movement> findByWorkspaceIdAndCategoryDescription(@Param("workspaceId") Long workspaceId,
                                                          @Param("categoryDescription") String categoryDescription);

    @Query("SELECT DISTINCT m FROM Movement m LEFT JOIN FETCH m.categories WHERE m.workspaceId = :workspaceId")
    List<Movement> findByWorkspaceIdWithCategories(@Param("workspaceId") Long workspaceId);

    List<Movement> findAllByOwnerId(Long ownerId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Movement m SET m.creditCycle = :cycle WHERE m.ownerId = :ownerId")
    int updateCreditCycleByOwner(@Param("ownerId") Long ownerId, @Param("cycle") CreditCycle cycle);
}
