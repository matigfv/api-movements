package api.movements.application.income;

import org.apache.commons.lang3.StringUtils;
import api.movements.shared.membership.RequiresMembership;
import api.movements.shared.membership.MembershipDomain;
import api.movements.shared.exception.EntityNotFoundException;
import api.movements.dto.income.IncomeToAdd;
import api.movements.domain.banks.BankRepository;
import api.movements.domain.income.IncomeRepository;
import api.movements.application.currencies.CurrencyResolver;
import api.movements.application.identity.UserService;
import api.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class IncomeAddService {
    private final IncomeRepository incomeRepository;
    private final UserService userService;
    private final IncomeMapper incomeMapper;
    private final WorkspaceContextService workspaceContextService;
    private final CurrencyResolver currencyResolver;
    private final BankRepository bankRepository;

    @Transactional
    public void loadIncome(IncomeToAdd incomeToAdd) {
        var workspaceId = workspaceContextService.getActiveWritableWorkspaceId();
        this.loadIncome(incomeToAdd, workspaceId);
    }

    @Transactional
    public void loadIncome(IncomeToAdd incomeToAdd, Long workspaceId) {
        var income = incomeMapper.toEntity(incomeToAdd);
        var userId = userService.getMe().id();
        income.setUserId(userId);
        income.setWorkspaceId(workspaceId);
        var currency = currencyResolver.resolve(incomeToAdd.currency().symbol(), workspaceId);
        income.setCurrency(currency);
        var bank = bankRepository.findByDescription(StringUtils.toRootUpperCase(StringUtils.trim(incomeToAdd.bank())))
                .orElseThrow(() -> new EntityNotFoundException("Banco no encontrado: " + incomeToAdd.bank()));
        income.setBank(bank);

        incomeRepository.save(income);
    }

    @Transactional
    @RequiresMembership(domain = MembershipDomain.INCOME)
    public void deleteIncome(Long id) {
        log.debug("Eliminando Income {}", id);
        var incomeToDelete = incomeRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Entidad no encontrada"));

        incomeRepository.delete(incomeToDelete);
    }
}
