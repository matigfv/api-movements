package api.m2.movements.application.currencies;

import api.m2.movements.domain.currencies.WorkspaceCurrency;
import api.m2.movements.domain.currencies.Currency;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.shared.exception.PermissionDeniedException;
import api.m2.movements.dto.currencies.CurrencyToAdd;
import api.m2.movements.dto.currencies.WorkspaceCurrencyRecord;
import api.m2.movements.infrastructure.currencies.WorkspaceCurrencyRepository;
import api.m2.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkspaceCurrencyService {

    private final WorkspaceCurrencyRepository workspaceCurrencyRepository;
    private final CurrencyAddService currencyAddService;
    private final WorkspaceContextService workspaceContextService;

    public List<WorkspaceCurrencyRecord> getWorkspaceCurrencies() {
        var workspaceId = workspaceContextService.getActiveWorkspaceId();
        return workspaceCurrencyRepository.findByWorkspaceId(workspaceId).stream()
                .map(this::toRecord)
                .toList();
    }

    @Transactional
    public WorkspaceCurrencyRecord addCurrency(CurrencyToAdd dto) {
        var workspaceId = workspaceContextService.getActiveWritableWorkspaceId();
        var currency = currencyAddService.addCurrency(dto.symbol(), dto.description());
        var workspaceCurrency = this.resolveWorkspaceCurrency(workspaceId, currency);
        return this.toRecord(workspaceCurrency);
    }

    @Transactional
    public void addDefaultCurrencies(Long workspaceId) {
        this.resolveWorkspaceCurrency(workspaceId, currencyAddService.getDefaultCurrency());
    }

    @Transactional
    public WorkspaceCurrency ensureCurrencyInWorkspace(Long workspaceId, Currency currency) {
        return this.resolveWorkspaceCurrency(workspaceId, currency);
    }

    @Transactional
    public void deleteCurrency(Long workspaceCurrencyId) {
        var workspaceId = workspaceContextService.getActiveWritableWorkspaceId();
        var workspaceCurrency = workspaceCurrencyRepository.findById(workspaceCurrencyId)
                .orElseThrow(() -> new EntityNotFoundException("Moneda no encontrada"));

        if (!workspaceCurrency.getWorkspaceId().equals(workspaceId)) {
            throw new PermissionDeniedException("No tenés permiso para eliminar esta moneda");
        }

        workspaceCurrencyRepository.delete(workspaceCurrency);
    }

    private WorkspaceCurrency resolveWorkspaceCurrency(Long workspaceId, Currency currency) {
        return workspaceCurrencyRepository.findByWorkspaceIdAndCurrencyId(workspaceId, currency.getId())
                .orElseGet(() -> workspaceCurrencyRepository.save(
                        WorkspaceCurrency.builder()
                                .workspaceId(workspaceId)
                                .currency(currency)
                                .build()));
    }

    private WorkspaceCurrencyRecord toRecord(WorkspaceCurrency workspaceCurrency) {
        var currency = workspaceCurrency.getCurrency();
        return WorkspaceCurrencyRecord.builder()
                .id(workspaceCurrency.getId())
                .symbol(currency.getSymbol())
                .description(currency.getDescription())
                .isDeletable(true)
                .build();
    }
}
