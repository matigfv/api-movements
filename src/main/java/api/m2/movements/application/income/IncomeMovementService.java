package api.m2.movements.application.income;

import lombok.Builder;
import api.m2.movements.shared.membership.RequiresMembership;
import api.m2.movements.domain.category.DefaultCategory;
import api.m2.movements.shared.membership.MembershipDomain;
import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.shared.util.GeneratedLedger;
import api.m2.movements.dto.category.CategoryUpdateRecord;
import api.m2.movements.dto.income.IncomeToAdd;
import api.m2.movements.dto.movements.MovementToAdd;
import api.m2.movements.infrastructure.income.IncomeRepository;
import api.m2.movements.infrastructure.movements.MovementRepository;
import api.m2.movements.application.currencies.CurrencyAddService;
import api.m2.movements.application.movements.MovementAddService;
import api.m2.movements.application.movements.SystemMovementAddService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class IncomeMovementService {
    private static final String RECURRING_INCOME_DESCRIPTION = "Ingreso recurrente";

    private final IncomeRepository incomeRepository;
    private final MovementRepository movementRepository;
    private final CurrencyAddService currencyAddService;
    private final MovementAddService movementAddService;
    private final SystemMovementAddService systemMovementAddService;

    public void addIngreso(@Valid IncomeToAdd incomeToAdd) {
        var currency = currencyAddService.findBySymbol(incomeToAdd.currency().symbol());
        movementAddService.saveMovement(
                this.buildIncomeMovement(incomeToAdd.amount(), currency.getSymbol(), incomeToAdd.bank(), "Sueldo Recibido"));
    }

    @Transactional
    @RequiresMembership(domain = MembershipDomain.INCOME)
    public void reloadIncome(Long id) {
        log.debug("Reloading Income {}", id);
        var income = incomeRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Ingreso no encontrada"));

        movementAddService.saveMovement(
                this.buildIncomeMovement(income.getAmount(), income.getCurrency().getSymbol(),
                        income.getBank().getDescription(), "Ingreso"));

        log.debug("Income {} recargado", id);
    }

    @Transactional
    public int generateRecurringIncomeForUser(Long userId) {
        var incomes = incomeRepository.findAllByUserId(userId);
        var alreadyGenerated = this.alreadyGenerated(userId, YearMonth.now(ZoneOffset.UTC));

        int generated = 0;
        for (var income : incomes) {
            var key = RecurringIncomeKey.builder()
                    .workspaceId(income.getWorkspaceId())
                    .amount(income.getAmount().stripTrailingZeros())
                    .currency(income.getCurrency().getSymbol())
                    .bank(income.getBank().getDescription())
                    .build();
            if (alreadyGenerated.consume(key)) {
                continue;
            }
            systemMovementAddService.saveMovement(
                    this.buildIncomeMovement(income.getAmount(), income.getCurrency().getSymbol(),
                            income.getBank().getDescription(), RECURRING_INCOME_DESCRIPTION),
                    income.getWorkspaceId(),
                    income.getUserId());
            generated++;
        }

        log.info("Ingresos recurrentes del usuario {}: {} generados, {} ya existían",
                userId, generated, incomes.size() - generated);
        return generated;
    }

    private GeneratedLedger<RecurringIncomeKey> alreadyGenerated(Long userId, YearMonth month) {
        var existing = movementRepository.findIncomesByOwnerAndDescriptionBetween(
                userId, RECURRING_INCOME_DESCRIPTION, month.atDay(1), month.plusMonths(1).atDay(1));
        return new GeneratedLedger<>(existing.stream()
                .map(movement -> RecurringIncomeKey.builder()
                        .workspaceId(movement.getWorkspaceId())
                        .amount(movement.getAmount().stripTrailingZeros())
                        .currency(movement.getCurrency().getSymbol())
                        .bank(movement.getBank() != null ? movement.getBank().getDescription() : null)
                        .build())
                .toList());
    }

    @Builder
    private record RecurringIncomeKey(Long workspaceId, BigDecimal amount, String currency, String bank) {
    }

    private MovementToAdd buildIncomeMovement(BigDecimal amount, String currencySymbol,
                                              String bankDescription, String description) {
        return MovementToAdd.builder()
                .amount(amount)
                .date(LocalDate.now(ZoneOffset.UTC))
                .description(description)
                .categories(List.of(CategoryUpdateRecord.builder().description(DefaultCategory.HOGAR.getDescription()).build()))
                .type(MovementType.INGRESO.name())
                .currency(currencySymbol)
                .bank(bankDescription)
                .build();
    }
}
