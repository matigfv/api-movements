package api.m2.movements.repositories;

import api.m2.movements.entities.movements.Movement;
import api.m2.movements.projections.MonthlyEvolutionProjection;
import api.m2.movements.projections.MonthlyUserCurrencyProjection;
import api.m2.movements.records.balance.BalanceByCategoryRecord;
import api.m2.movements.records.balance.CategoryAmountRecord;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Consultas de solo lectura de reportes (balances, totales por mes/moneda, evolución, pivote USD)
 * sobre la tabla de movimientos. Separadas de {@link MovementRepository}, que queda para el CRUD,
 * la búsqueda paginada y los lookups de los jobs.
 */
public interface MovementReportRepository extends Repository<Movement, Long> {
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
}
