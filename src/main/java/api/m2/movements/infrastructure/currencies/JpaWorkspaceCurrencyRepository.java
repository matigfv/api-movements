package api.m2.movements.infrastructure.currencies;

import api.m2.movements.domain.currencies.WorkspaceCurrency;
import api.m2.movements.domain.currencies.WorkspaceCurrencyRepository;
import api.m2.movements.infrastructure.currencies.datasource.jpa.WorkspaceCurrencyJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaWorkspaceCurrencyRepository implements WorkspaceCurrencyRepository {

    private final WorkspaceCurrencyJpaRepository jpa;

    @Override
    public void delete(WorkspaceCurrency entity) {
        this.jpa.delete(entity);
    }

    @Override
    public Optional<WorkspaceCurrency> findById(Long id) {
        return this.jpa.findById(id);
    }

    @Override
    public Optional<WorkspaceCurrency> findByIdFetchCurrency(Long id) {
        return this.jpa.findByIdFetchCurrency(id);
    }

    @Override
    public List<WorkspaceCurrency> findByWorkspaceId(Long workspaceId) {
        return this.jpa.findByWorkspaceId(workspaceId);
    }

    @Override
    public Optional<WorkspaceCurrency> findByWorkspaceIdAndCurrencyId(Long workspaceId, Long currencyId) {
        return this.jpa.findByWorkspaceIdAndCurrencyId(workspaceId, currencyId);
    }

    @Override
    public WorkspaceCurrency save(WorkspaceCurrency entity) {
        return this.jpa.save(entity);
    }
}
