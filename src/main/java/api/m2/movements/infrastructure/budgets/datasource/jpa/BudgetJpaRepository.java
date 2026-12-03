package api.m2.movements.infrastructure.budgets.datasource.jpa;

import api.m2.movements.domain.budgets.Budget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BudgetJpaRepository extends JpaRepository<Budget, Long> {

    @Query("""
            SELECT b FROM Budget b
            JOIN FETCH b.category c
            JOIN FETCH b.currency cur
            WHERE b.workspaceId = :workspaceId
              AND c.category.description = :categoryDescription
              AND cur.symbol = :currencySymbol
            """)
    Optional<Budget> findByWorkspaceCategoryDescriptionAndCurrency(
            @Param("workspaceId") Long workspaceId,
            @Param("categoryDescription") String categoryDescription,
            @Param("currencySymbol") String currencySymbol
    );

    @Query("""
            SELECT b FROM Budget b
            JOIN FETCH b.category
            JOIN FETCH b.currency
            WHERE b.workspaceId = :workspaceId
              AND b.currency.symbol = :currencySymbol
              AND (b.year IS NULL OR (b.year = :year AND (b.month IS NULL OR b.month = :month)))
            """)
    List<Budget> findByWorkspaceCurrencyAndPeriod(
            @Param("workspaceId") Long workspaceId,
            @Param("currencySymbol") String currencySymbol,
            @Param("year") int year,
            @Param("month") int month
    );

    @Query("""
            SELECT b FROM Budget b
            JOIN FETCH b.category
            JOIN FETCH b.currency
            WHERE b.workspaceId = :workspaceId
              AND (b.year IS NULL OR (b.year = :year AND (b.month IS NULL OR b.month = :month)))
            """)
    List<Budget> findByWorkspaceAndPeriod(
            @Param("workspaceId") Long workspaceId,
            @Param("year") int year,
            @Param("month") int month
    );

    @Query(value = """
            SELECT COALESCE(SUM(CASE WHEN m.type = 'REINTEGRO' THEN -m.amount ELSE m.amount END), 0)
            FROM movements m
            INNER JOIN movement_categories mc ON mc.movement_id = m.id
            INNER JOIN workspace_categories wc ON mc.workspace_category_id = wc.id
            INNER JOIN category ca ON wc.category_id = ca.id
            INNER JOIN currency c  ON m.currency_id  = c.id
            WHERE m.workspace_id   = :workspaceId
              AND ca.description = :categoryDescription
              AND c.symbol       = :currencySymbol
              AND YEAR(m.date)   = :year
              AND MONTH(m.date)  = :month
              AND m.type        != 'INGRESO'
            """, nativeQuery = true)
    BigDecimal sumSpentByCategoryAndPeriod(
            @Param("workspaceId") Long workspaceId,
            @Param("categoryDescription") String categoryDescription,
            @Param("currencySymbol") String currencySymbol,
            @Param("year") int year,
            @Param("month") int month
    );

    @Query(value = """
            SELECT COALESCE(SUM(CASE WHEN m.type = 'REINTEGRO' THEN -m.amount ELSE m.amount END), 0)
            FROM movements m
            INNER JOIN movement_categories mc ON mc.movement_id = m.id
            INNER JOIN workspace_categories wc ON mc.workspace_category_id = wc.id
            INNER JOIN category ca ON wc.category_id = ca.id
            INNER JOIN currency c  ON m.currency_id  = c.id
            WHERE m.workspace_id   = :workspaceId
              AND ca.description = :categoryDescription
              AND c.symbol       = :currencySymbol
              AND YEAR(m.date)   = :year
              AND m.type        != 'INGRESO'
            """, nativeQuery = true)
    BigDecimal sumSpentByCategoryAndYear(
            @Param("workspaceId") Long workspaceId,
            @Param("categoryDescription") String categoryDescription,
            @Param("currencySymbol") String currencySymbol,
            @Param("year") int year
    );
}
