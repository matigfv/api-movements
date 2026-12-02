package api.m2.movements.domain.currencies;

import java.util.List;
import java.util.Optional;

public interface WorkspaceCurrencyRepository {

    void delete(WorkspaceCurrency entity);

    Optional<WorkspaceCurrency> findById(Long id);

    Optional<WorkspaceCurrency> findByIdFetchCurrency(Long id);

    List<WorkspaceCurrency> findByWorkspaceId(Long workspaceId);

    Optional<WorkspaceCurrency> findByWorkspaceIdAndCurrencyId(Long workspaceId, Long currencyId);

    WorkspaceCurrency save(WorkspaceCurrency entity);
}
