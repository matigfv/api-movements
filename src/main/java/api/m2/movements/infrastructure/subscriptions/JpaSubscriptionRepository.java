package api.m2.movements.infrastructure.subscriptions;

import api.m2.movements.domain.subscriptions.Subscription;
import api.m2.movements.domain.subscriptions.SubscriptionRepository;
import api.m2.movements.infrastructure.subscriptions.datasource.jpa.SubscriptionJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaSubscriptionRepository implements SubscriptionRepository {

    private final SubscriptionJpaRepository jpa;

    @Override
    public void delete(Subscription entity) {
        this.jpa.delete(entity);
    }

    @Override
    public Optional<Subscription> findById(Long id) {
        return this.jpa.findById(id);
    }

    @Override
    public Optional<Subscription> findByIdWithCurrency(Long id) {
        return this.jpa.findByIdWithCurrency(id);
    }

    @Override
    public List<Subscription> findByWorkspaceAndCurrencyAndLastPayment(Long workspaceId, List<String> symbols, LocalDate lastPayment) {
        return this.jpa.findByWorkspaceAndCurrencyAndLastPayment(workspaceId, symbols, lastPayment);
    }

    @Override
    public List<Subscription> findOverdueUnpaidAndUnnotified(int year, int month) {
        return this.jpa.findOverdueUnpaidAndUnnotified(year, month);
    }

    @Override
    public List<Subscription> findUnpaidByWorkspaceAndMonth(Long workspaceId, int year, int month) {
        return this.jpa.findUnpaidByWorkspaceAndMonth(workspaceId, year, month);
    }

    @Override
    public Subscription save(Subscription entity) {
        return this.jpa.save(entity);
    }
}
