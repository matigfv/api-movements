package api.m2.movements.repositories;

import api.m2.movements.entities.movements.Movement;
import api.m2.movements.projections.MonthlyEvolutionProjection;
import api.m2.movements.projections.MonthlyUserCurrencyProjection;
import api.m2.movements.records.balance.BalanceByCategoryRecord;
import api.m2.movements.records.balance.CategoryAmountRecord;
import api.m2.movements.records.movements.MovementSearchFilterRecord;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface MovementRepository extends JpaRepository<Movement, Long> {

    Optional<Movement> findByWorkspaceIdAndClientId(Long workspaceId, String clientId);

    @Query(value = """
            SELECT COALESCE(SUM(m.amount), 0)
            FROM movements m
            WHERE m.user_id = :userId
                  AND (m.cash_date >= :startDate)
                  AND (m.cash_date <= :endDate)
                  AND m.type IN (:type)
                  AND m.currency_id IN (:currencies)
                   AND m.workspace_id IN (:groups)
            """, nativeQuery = true)
    BigDecimal getBalanceByFilters(LocalDate startDate, LocalDate endDate,
                                   Long userId,
                                   List<String> type,
                                   List<Integer> groups,
                                   List<Integer> currencies);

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


    // Un REINTEGRO resta del total de su categoría (ver getCategoryTotalsByMonth) en vez de
    // sumar aparte — por eso el SUM le da signo negativo en vez de excluirlo del todo.
    @Query(value = """
        SELECT
                    ca.description AS category,
                    CAST(YEAR(g.cash_date) AS SIGNED) as year,
                    CAST(MONTH(g.cash_date) AS SIGNED) as month,
                    c.symbol AS currencySymbol,
                    SUM(CASE WHEN g.type = "REINTEGRO" THEN -g.amount ELSE g.amount END) AS total
                        FROM movements g
                        INNER JOIN currency c ON g.currency_id = c.id
                        INNER JOIN movement_categories mc ON mc.movement_id = g.id
                        INNER JOIN category ca ON mc.category_id = ca.id
                            WHERE YEAR(g.cash_date) = :year AND MONTH(g.cash_date) = :month
                                  AND g.type !="INGRESO"
                                   AND g.workspace_id IN (:groups)
                              AND c.symbol IN (:currencies)
                        GROUP BY ca.description, CAST(YEAR(g.cash_date) AS SIGNED), c.symbol, CAST(MONTH(g.cash_date) AS SIGNED), g.workspace_id
    """, nativeQuery = true)
    Set<BalanceByCategoryRecord> getBalanceWithCategoryByYear(Integer year,
                                                              Integer month,
                                                              List<Integer> groups,
                                                              List<String> currencies);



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

    // Nativa (no JPQL) porque agrupa por cash_date, columna generada que la entidad no mapea.
    @Query(value = """
    SELECT MONTH(m.cash_date) AS month,
           c.symbol           AS currencySymbol,
           SUM(CASE WHEN m.type IN ('DEBITO', 'CREDITO') THEN m.amount
                    WHEN m.type = 'REINTEGRO' THEN -m.amount
                    ELSE 0 END) AS spent,
           SUM(CASE WHEN m.type = 'INGRESO' THEN m.amount ELSE 0 END) AS income
    FROM movements m
    JOIN currency c ON m.currency_id = c.id
    WHERE YEAR(m.cash_date) = :year
      AND (:#{#workspaceIds == null || #workspaceIds.isEmpty()} = true
           OR m.workspace_id IN (:workspaceIds))
    GROUP BY MONTH(m.cash_date), c.symbol
    ORDER BY MONTH(m.cash_date)
    """, nativeQuery = true)
    List<MonthlyEvolutionProjection> findMonthlyEvolution(
            @Param("year") Integer year,
            @Param("workspaceIds") List<Long> workspaceIds
    );

    @Query(value = """
            SELECT COALESCE(SUM(m.amount), 0)
            FROM movements m
            INNER JOIN currency c ON m.currency_id = c.id
            WHERE m.workspace_id = :workspaceId
              AND YEAR(m.cash_date) = :year
              AND MONTH(m.cash_date) = :month
              AND m.type = :type
              AND c.symbol = :currency
            """, nativeQuery = true)
    BigDecimal getTotalByTypeAndMonth(Long workspaceId, Integer year, Integer month, String type, String currency);

    @Query(value = """
            SELECT COUNT(*)
            FROM movements m
            INNER JOIN currency c ON m.currency_id = c.id
            WHERE m.workspace_id = :workspaceId
              AND YEAR(m.date) = :year
              AND MONTH(m.date) = :month
              AND c.symbol = :currency
            """, nativeQuery = true)
    long countByMonthAndCurrency(Long workspaceId, Integer year, Integer month, String currency);

    /**
     * Por cada (usuario, moneda) del workspace en ese mes: cuántos movimientos cargó y cuánto
     * suman los de gasto (DEBITO + CREDITO, netos de sus REINTEGRO). Solo movimientos con
     * user_id — los generados por el sistema (ingresos recurrentes, cuotas de crédito) no se le
     * atribuyen a nadie.
     */
    @Query(value = """
            SELECT m.user_id                                                             AS userId,
                   c.symbol                                                              AS currency,
                   COUNT(*)                                                              AS movementCount,
                   COALESCE(SUM(CASE WHEN m.type IN ('DEBITO', 'CREDITO') THEN m.amount
                                     WHEN m.type = 'REINTEGRO' THEN -m.amount
                                     ELSE 0 END), 0)                                      AS totalSpent
            FROM movements m
            INNER JOIN currency c ON m.currency_id = c.id
            WHERE m.workspace_id = :workspaceId
              AND YEAR(m.cash_date) = :year
              AND MONTH(m.cash_date) = :month
              AND m.user_id IS NOT NULL
            GROUP BY m.user_id, c.symbol
            """, nativeQuery = true)
    List<MonthlyUserCurrencyProjection> getUserTotalsByMonth(Long workspaceId, Integer year, Integer month);

    @Query(value = """
            SELECT COALESCE(SUM(m.amount / m.exchange_rate), 0)
            FROM movements m
            WHERE m.workspace_id = :workspaceId
              AND YEAR(m.cash_date) = :year
              AND MONTH(m.cash_date) = :month
              AND m.type = :type
              AND m.exchange_rate IS NOT NULL
            """, nativeQuery = true)
    BigDecimal getTotalInUsdByTypeAndMonth(Long workspaceId, Integer year, Integer month, String type);

    /**
     * Igual que {@link #getTotalByTypeAndMonth}, pero acepta varios tipos a la vez (p. ej.
     * DEBITO + CREDITO como "gasto") en vez de uno solo — usado por {@code ProjectionService}.
     */
    @Query(value = """
            SELECT COALESCE(SUM(m.amount), 0)
            FROM movements m
            INNER JOIN currency c ON m.currency_id = c.id
            WHERE m.workspace_id = :workspaceId
              AND YEAR(m.cash_date) = :year
              AND MONTH(m.cash_date) = :month
              AND m.type IN (:types)
              AND c.symbol = :currency
            """, nativeQuery = true)
    BigDecimal getTotalByTypesAndMonth(Long workspaceId, Integer year, Integer month,
                                        List<String> types, String currency);

    /** Igual que {@link #getTotalInUsdByTypeAndMonth}, pero acepta varios tipos a la vez. */
    @Query(value = """
            SELECT COALESCE(SUM(m.amount / m.exchange_rate), 0)
            FROM movements m
            WHERE m.workspace_id = :workspaceId
              AND YEAR(m.cash_date) = :year
              AND MONTH(m.cash_date) = :month
              AND m.type IN (:types)
              AND m.exchange_rate IS NOT NULL
            """, nativeQuery = true)
    BigDecimal getTotalInUsdByTypesAndMonth(Long workspaceId, Integer year, Integer month, List<String> types);

    @Query(value = """
            SELECT COALESCE(SUM(m.amount / m.exchange_rate), 0)
            FROM movements m
            WHERE m.workspace_id = :workspaceId
              AND m.cash_date <= CURRENT_DATE
              AND m.type IN (:types)
              AND m.exchange_rate IS NOT NULL
            """, nativeQuery = true)
    BigDecimal getTotalInUsdByTypes(Long workspaceId, List<String> types);

    @Query(value = """
            SELECT COALESCE(SUM(m.amount), 0)
            FROM movements m
            INNER JOIN currency c ON m.currency_id = c.id
            WHERE m.workspace_id = :workspaceId
              AND m.cash_date <= CURRENT_DATE
              AND m.type IN (:types)
              AND c.symbol = :currency
            """, nativeQuery = true)
    BigDecimal getTotalByTypes(Long workspaceId, List<String> types, String currency);

    @Query(value = """
            SELECT COALESCE(SUM(m.amount / m.exchange_rate), 0)
            FROM movements m
            INNER JOIN currency c ON m.currency_id = c.id
            WHERE m.workspace_id = :workspaceId
              AND YEAR(m.cash_date) = :year
              AND MONTH(m.cash_date) = :month
              AND m.type IN (:types)
              AND m.exchange_rate IS NOT NULL
              AND c.symbol <> :currency
            """, nativeQuery = true)
    BigDecimal getTotalInUsdByTypesAndMonthExcludingCurrency(Long workspaceId, Integer year, Integer month,
                                                              List<String> types, String currency);

    @Query(value = """
            SELECT COALESCE(SUM(m.amount / m.exchange_rate), 0)
            FROM movements m
            INNER JOIN currency c ON m.currency_id = c.id
            WHERE m.workspace_id = :workspaceId
              AND m.cash_date <= CURRENT_DATE
              AND m.type IN (:types)
              AND m.exchange_rate IS NOT NULL
              AND c.symbol <> :currency
            """, nativeQuery = true)
    BigDecimal getTotalInUsdByTypesExcludingCurrency(Long workspaceId, List<String> types, String currency);

    // Un REINTEGRO categorizado igual que el gasto que reembolsa resta de ese gasto en vez de
    // sumar aparte — por eso entra al WHERE junto con DEBITO/CREDITO pero con signo negativo en
    // el SUM. Servicio con $100 en DEBITO y un reintegro de $60 en la misma categoría → $40 neto.
    @Query(value = """
            SELECT ca.description
            FROM movements m
            INNER JOIN movement_categories mc ON mc.movement_id = m.id
            INNER JOIN category ca ON mc.category_id = ca.id
            INNER JOIN currency c ON m.currency_id = c.id
            WHERE m.workspace_id = :workspaceId
              AND YEAR(m.cash_date) = :year
              AND MONTH(m.cash_date) = :month
              AND m.type IN ('DEBITO', 'CREDITO', 'REINTEGRO')
              AND c.symbol = :currency
            GROUP BY ca.description
            ORDER BY SUM(CASE WHEN m.type = 'REINTEGRO' THEN -m.amount ELSE m.amount END) DESC
            LIMIT 1
            """, nativeQuery = true)
    Optional<String> getTopCategoryByMonth(Long workspaceId, Integer year, Integer month, String currency);

    @Query(value = """
            SELECT ca.description AS category,
                   COALESCE(SUM(CASE WHEN m.type = 'REINTEGRO' THEN -m.amount ELSE m.amount END), 0) AS amount
            FROM movements m
            INNER JOIN movement_categories mc ON mc.movement_id = m.id
            INNER JOIN category ca ON mc.category_id = ca.id
            INNER JOIN currency c ON m.currency_id = c.id
            WHERE m.workspace_id = :workspaceId
              AND YEAR(m.cash_date) = :year
              AND MONTH(m.cash_date) = :month
              AND m.type IN ('DEBITO', 'CREDITO', 'REINTEGRO')
              AND c.symbol = :currency
            GROUP BY ca.description
            ORDER BY amount DESC
            """, nativeQuery = true)
    List<CategoryAmountRecord> getCategoryTotalsByMonth(Long workspaceId, Integer year, Integer month, String currency);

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
