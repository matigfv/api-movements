package api.m2.movements.domain.subscriptions;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SubscriptionRepository {

    void delete(Subscription entity);

    Optional<Subscription> findById(Long id);

    Optional<Subscription> findByIdWithCurrency(Long id);

    List<Subscription> findByWorkspaceAndCurrencyAndLastPayment(Long workspaceId, List<String> symbols, LocalDate lastPayment);

    List<Subscription> findOverdueUnpaidAndUnnotified(int year, int month);

    List<Subscription> findUnpaidByWorkspaceAndMonth(Long workspaceId, int year, int month);

    Subscription save(Subscription entity);
}
