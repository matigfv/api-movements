package api.m2.movements.infrastructure.subscriptions;

import api.m2.movements.domain.subscriptions.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    @Query(value = """
       SELECT DISTINCT s
       FROM Subscription s
       JOIN FETCH s.currency c
       WHERE s.workspaceId = :workspaceId
         AND (:symbols IS NULL OR c.symbol IN :symbols)
         AND (:lastPayment IS NULL OR s.lastPayment = :lastPayment)
""")
    List<Subscription> findByWorkspaceAndCurrencyAndLastPayment(
            @Param("workspaceId") Long workspaceId,
            @Param("symbols") List<String> symbols,
            @Param("lastPayment") LocalDate lastPayment
    );

    @Query(value = """
    SELECT s
    FROM Subscription s
    JOIN FETCH s.currency c
    WHERE s.id = :id
""")
    Optional<Subscription> findByIdWithCurrency(Long id);

    @Query(value = """
    SELECT s
    FROM Subscription s
    WHERE (s.lastPayment IS NULL
            OR YEAR(s.lastPayment) != :year
            OR MONTH(s.lastPayment) != :month)
      AND (s.overdueNotifiedYear IS NULL
            OR s.overdueNotifiedYear != :year
            OR s.overdueNotifiedMonth != :month)
""")
    List<Subscription> findOverdueUnpaidAndUnnotified(
            @Param("year") int year,
            @Param("month") int month
    );

    @Query(value = """
    SELECT s
    FROM Subscription s
    JOIN FETCH s.currency c
    WHERE s.workspaceId = :workspaceId
      AND (s.lastPayment IS NULL
            OR YEAR(s.lastPayment) != :year
            OR MONTH(s.lastPayment) != :month)
""")
    List<Subscription> findUnpaidByWorkspaceAndMonth(
            @Param("workspaceId") Long workspaceId,
            @Param("year") int year,
            @Param("month") int month
    );
}

