package api.m2.movements.application.budgets;

import api.m2.movements.application.category.WorkspaceCategoryAssociationService;
import api.m2.movements.domain.category.WorkspaceCategory;
import api.m2.movements.shared.membership.RequiresMembership;
import api.m2.movements.shared.membership.MembershipDomain;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.dto.budgets.BudgetToAdd;
import api.m2.movements.dto.budgets.BudgetToUpdate;
import api.m2.movements.domain.budgets.BudgetRepository;
import api.m2.movements.domain.category.CategoryRepository;
import api.m2.movements.domain.currencies.CurrencyRepository;
import api.m2.movements.application.currencies.WorkspaceCurrencyService;
import api.m2.movements.application.identity.WorkspaceContextService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class BudgetAddService {

    private final BudgetRepository budgetRepository;
    private final BudgetMapper budgetMapper;
    private final CategoryRepository categoryRepository;
    private final WorkspaceCategoryAssociationService associationService;
    private final CurrencyRepository currencyRepository;
    private final WorkspaceCurrencyService workspaceCurrencyService;
    private final WorkspaceContextService workspaceContextService;

    @Transactional
    public void save(@Valid BudgetToAdd dto) {
        var workspaceId = workspaceContextService.getActiveWritableWorkspaceId();
        var budget = budgetMapper.toEntity(dto, currencyRepository);
        budget.setCategory(this.resolveCategory(dto.category(), workspaceId));
        budget.setWorkspaceId(workspaceId);
        workspaceCurrencyService.ensureCurrencyInWorkspace(workspaceId, budget.getCurrency());
        budgetRepository.save(budget);
        log.debug("Presupuesto creado: workspaceId={}, category={}, currency={}",
                workspaceId, dto.category(), dto.currency());
    }

    @Transactional
    @RequiresMembership(domain = MembershipDomain.BUDGET, idParamIndex = 1)
    public void update(@Valid BudgetToUpdate dto, Long id) {
        var budget = budgetRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Presupuesto no encontrado: " + id));
        budget.setAmount(dto.amount());
        budgetRepository.save(budget);
    }

    @Transactional
    @RequiresMembership(domain = MembershipDomain.BUDGET)
    public void delete(Long id) {
        if (!budgetRepository.existsById(id)) {
            throw new EntityNotFoundException("Presupuesto no encontrado: " + id);
        }
        budgetRepository.deleteById(id);
    }

    private WorkspaceCategory resolveCategory(String description, Long workspaceId) {
        if (description == null) {
            return null;
        }
        var category = categoryRepository.findByDescription(description)
                .orElseThrow(() -> new EntityNotFoundException("Categoría no encontrada: " + description));
        return associationService.ensureCategoryInWorkspace(workspaceId, category);
    }
}
