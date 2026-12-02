package api.m2.movements.application.balance;

import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.infrastructure.balance.MonthlyUserCurrencyProjection;
import api.m2.movements.dto.balance.CategoryAmountRecord;
import api.m2.movements.dto.balance.MonthlySummaryByCurrencyRecord;
import api.m2.movements.dto.balance.MonthlySummaryComparisonRecord;
import api.m2.movements.dto.balance.MonthlySummaryResponse;
import api.m2.movements.dto.balance.MonthlySummaryUnifiedRecord;
import api.m2.movements.dto.balance.MonthlySummaryUserRecord;
import api.m2.movements.infrastructure.balance.datasource.jpa.MovementReportRepository;
import api.m2.movements.domain.currencies.WorkspaceCurrencyRepository;
import api.m2.movements.application.identity.UserService;
import api.m2.movements.application.identity.WorkspaceQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MonthlySummaryService {

    private final MovementReportRepository movementRepository;
    private final WorkspaceCurrencyRepository workspaceCurrencyRepository;
    private final UserService userService;
    private final WorkspaceQueryService workspaceQueryService;

    public MonthlySummaryResponse getSummary(Long workspaceId, Integer year, Integer month) {
        Long userId = userService.getMe().id();
        workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, userId);
        return this.computeSummary(workspaceId, year, month);
    }

    public List<MonthlySummaryUserRecord> getUserBreakdown(Long workspaceId, Integer year, Integer month) {
        Long callerId = userService.getMe().id();
        workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, callerId);

        List<MonthlyUserCurrencyProjection> rows =
                movementRepository.getUserTotalsByMonth(workspaceId, year, month);
        if (rows.isEmpty()) {
            return List.of();
        }

        List<Long> userIds = rows.stream().map(MonthlyUserCurrencyProjection::getUserId).distinct().toList();
        Map<Long, String> namesById = userService.getUserDisplayNamesByIds(userIds);

        Map<Long, List<MonthlySummaryUserRecord.PerCurrency>> byUser = rows.stream()
                .collect(Collectors.groupingBy(
                        MonthlyUserCurrencyProjection::getUserId,
                        Collectors.mapping(row -> MonthlySummaryUserRecord.PerCurrency.builder()
                                .currency(row.getCurrency())
                                .movementCount(row.getMovementCount())
                                .totalSpent(row.getTotalSpent())
                                .build(), Collectors.toList())));

        return byUser.entrySet().stream()
                .map(entry -> MonthlySummaryUserRecord.builder()
                        .userId(entry.getKey())
                        .name(namesById.getOrDefault(entry.getKey(), "#" + entry.getKey()))
                        .perCurrency(entry.getValue().stream()
                                .sorted(Comparator.comparing(MonthlySummaryUserRecord.PerCurrency::currency))
                                .toList())
                        .build())
                .sorted(Comparator.comparing(MonthlySummaryUserRecord::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public MonthlySummaryResponse computeSummary(Long workspaceId, Integer year, Integer month) {
        YearMonth prev = YearMonth.of(year, month).minusMonths(1);
        int prevYear = prev.getYear();
        int prevMonth = prev.getMonthValue();

        List<String> currencies = workspaceCurrencyRepository.findByWorkspaceId(workspaceId).stream()
                .map(workspaceCurrency -> workspaceCurrency.getCurrency().getSymbol())
                .toList();

        List<MonthlySummaryByCurrencyRecord> perCurrency = currencies.stream()
                .map(currency -> this.buildCurrencySummary(workspaceId, year, month, prevYear, prevMonth, currency))
                .toList();

        MonthlySummaryUnifiedRecord totalUsd =
                this.buildUnifiedUsd(workspaceId, year, month, prevYear, prevMonth);

        return MonthlySummaryResponse.builder()
                .year(year)
                .month(month)
                .totalUsd(totalUsd)
                .perCurrency(perCurrency)
                .build();
    }

    private MonthlySummaryByCurrencyRecord buildCurrencySummary(Long workspaceId, int year, int month,
                                                                 int prevYear, int prevMonth, String currency) {
        long movementCount = movementRepository.countByMonthAndCurrency(workspaceId, year, month, currency);
        BigDecimal income = this.getTotalByCurrency(workspaceId, year, month, MovementType.INGRESO, currency);
        BigDecimal spentDebit = this.getTotalByCurrency(workspaceId, year, month, MovementType.DEBITO, currency);
        BigDecimal spentCredit = this.getTotalByCurrency(workspaceId, year, month, MovementType.CREDITO, currency);
        BigDecimal reintegro = this.getTotalByCurrency(workspaceId, year, month, MovementType.REINTEGRO, currency);
        BigDecimal spent = spentDebit.add(spentCredit).subtract(reintegro);
        String topCategory = movementRepository.getTopCategoryByMonth(workspaceId, year, month, currency).orElse(null);
        List<CategoryAmountRecord> spendingByCategory =
                movementRepository.getCategoryTotalsByMonth(workspaceId, year, month, currency);

        BigDecimal prevIncome =
                this.getTotalByCurrency(workspaceId, prevYear, prevMonth, MovementType.INGRESO, currency);
        BigDecimal prevSpent = this.getSpentByCurrency(workspaceId, prevYear, prevMonth, currency);

        return MonthlySummaryByCurrencyRecord.builder()
                .currency(currency)
                .movementCount(movementCount)
                .totalIncome(income)
                .totalSpent(spent)
                .totalSpentDebit(spentDebit)
                .totalSpentCredit(spentCredit)
                .net(income.subtract(spent))
                .topSpendingCategory(topCategory)
                .vsPreviousMonth(MonthlySummaryComparisonRecord.builder()
                        .previousMonthIncome(prevIncome)
                        .previousMonthSpent(prevSpent)
                        .spentDelta(spent.subtract(prevSpent))
                        .incomeDelta(income.subtract(prevIncome))
                        .build())
                .spendingByCategory(spendingByCategory)
                .build();
    }

    private MonthlySummaryUnifiedRecord buildUnifiedUsd(Long workspaceId, int year, int month,
                                                         int prevYear, int prevMonth) {
        BigDecimal income = this.getTotalInUsd(workspaceId, year, month, MovementType.INGRESO);
        BigDecimal spentDebit = this.getTotalInUsd(workspaceId, year, month, MovementType.DEBITO);
        BigDecimal spentCredit = this.getTotalInUsd(workspaceId, year, month, MovementType.CREDITO);
        BigDecimal reintegro = this.getTotalInUsd(workspaceId, year, month, MovementType.REINTEGRO);
        BigDecimal spent = spentDebit.add(spentCredit).subtract(reintegro);

        BigDecimal prevIncome = this.getTotalInUsd(workspaceId, prevYear, prevMonth, MovementType.INGRESO);
        BigDecimal prevSpent = this.getSpentInUsd(workspaceId, prevYear, prevMonth);

        return MonthlySummaryUnifiedRecord.builder()
                .totalIncome(income)
                .totalSpent(spent)
                .totalSpentDebit(spentDebit)
                .totalSpentCredit(spentCredit)
                .net(income.subtract(spent))
                .vsPreviousMonth(MonthlySummaryComparisonRecord.builder()
                        .previousMonthIncome(prevIncome)
                        .previousMonthSpent(prevSpent)
                        .spentDelta(spent.subtract(prevSpent))
                        .incomeDelta(income.subtract(prevIncome))
                        .build())
                .build();
    }

    private BigDecimal getTotalByCurrency(Long workspaceId, int year, int month, MovementType type, String currency) {
        return movementRepository.getTotalByTypeAndMonth(workspaceId, year, month, type.name(), currency);
    }

    private BigDecimal getTotalInUsd(Long workspaceId, int year, int month, MovementType type) {
        return movementRepository.getTotalInUsdByTypeAndMonth(workspaceId, year, month, type.name());
    }

    private BigDecimal getSpentByCurrency(Long workspaceId, int year, int month, String currency) {
        return this.getTotalByCurrency(workspaceId, year, month, MovementType.DEBITO, currency)
                .add(this.getTotalByCurrency(workspaceId, year, month, MovementType.CREDITO, currency))
                .subtract(this.getTotalByCurrency(workspaceId, year, month, MovementType.REINTEGRO, currency));
    }

    private BigDecimal getSpentInUsd(Long workspaceId, int year, int month) {
        return this.getTotalInUsd(workspaceId, year, month, MovementType.DEBITO)
                .add(this.getTotalInUsd(workspaceId, year, month, MovementType.CREDITO))
                .subtract(this.getTotalInUsd(workspaceId, year, month, MovementType.REINTEGRO));
    }
}
