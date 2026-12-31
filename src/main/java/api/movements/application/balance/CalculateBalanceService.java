package api.movements.application.balance;

import org.apache.commons.lang3.StringUtils;
import api.movements.domain.balance.BalanceEnum;
import api.movements.domain.movements.MovementType;
import api.movements.shared.exception.EntityNotFoundException;
import api.movements.dto.balance.BalanceByCategoryRecord;
import api.movements.dto.balance.BalanceFilterRecord;
import api.movements.dto.balance.BalanceMonthlyEvolutionRecord;
import api.movements.dto.balance.RecoveryTimeRecord;
import api.movements.domain.currencies.CurrencyRepository;
import api.movements.infrastructure.balance.datasource.jpa.MovementReportRepository;
import api.movements.application.identity.UserService;
import api.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class CalculateBalanceService {
    private static final int SCALE = 2;

    private final MovementReportRepository movementRepository;
    private final UserService userService;
    private final CurrencyRepository currencyRepository;
    private final BalanceEvolutionMapper balanceEvolutionMapper;
    private final WorkspaceContextService workspaceContextService;

    @Transactional(readOnly = true)
    public Map<BalanceEnum, BigDecimal> getBalance(BalanceFilterRecord balanceFilterRecord) {
        var userId = userService.getMe().id();
        var workspaceId = workspaceContextService.getActiveWorkspaceId();
        var currencies = currencyRepository.findAllBySymbol(balanceFilterRecord.currencies());

        var ingresos = movementRepository.getBalanceByFilters(
                balanceFilterRecord.startDate(),
                balanceFilterRecord.endDate(),
                userId,
                MovementType.INGRESO_TYPES,
                List.of(workspaceId.intValue()),
                currencies);

        var gastoBruto = movementRepository.getBalanceByFilters(
                balanceFilterRecord.startDate(),
                balanceFilterRecord.endDate(),
                userId,
                MovementType.GASTO_TYPES,
                List.of(workspaceId.intValue()),
                currencies);

        var reintegros = movementRepository.getBalanceByFilters(
                balanceFilterRecord.startDate(),
                balanceFilterRecord.endDate(),
                userId,
                MovementType.REINTEGRO_TYPES,
                List.of(workspaceId.intValue()),
                currencies);

        Map<BalanceEnum, BigDecimal> result = new EnumMap<>(BalanceEnum.class);
        result.put(BalanceEnum.INGRESO, ingresos);
        result.put(BalanceEnum.GASTO, gastoBruto.subtract(reintegros));

        return result;
    }

    @Transactional(readOnly = true)
    public Set<BalanceByCategoryRecord> getBalanceWithCategoryByYear(BalanceFilterRecord balanceFilterRecord) {
        var workspaceId = workspaceContextService.getActiveWorkspaceId();
        return movementRepository.getBalanceWithCategoryByYear(
                balanceFilterRecord.startDate().getYear(),
                balanceFilterRecord.startDate().getMonthValue(),
                List.of(workspaceId.intValue()),
                balanceFilterRecord.currencies());
    }

    @Transactional(readOnly = true)
    public List<BalanceMonthlyEvolutionRecord> getMonthlyEvolution(Integer year) {
        var workspaceId = workspaceContextService.getActiveWorkspaceId();
        return balanceEvolutionMapper.toRecordsWithFilledMonths(
                movementRepository.findMonthlyEvolution(year, new ArrayList<>(List.of(workspaceId)))
        );
    }

    @Transactional(readOnly = true)
    public RecoveryTimeRecord calculateRecoveryTime(BigDecimal amount, String currencySymbol, Integer months) {
        var workspaceId = workspaceContextService.getActiveWorkspaceId();
        var normalizedSymbol = StringUtils.toRootUpperCase(StringUtils.trim(currencySymbol));
        currencyRepository.findBySymbol(normalizedSymbol)
                .orElseThrow(() -> new EntityNotFoundException("Moneda no encontrada: " + normalizedSymbol));

        var lastClosedMonth = YearMonth.from(LocalDate.now(ZoneOffset.UTC)).minusMonths(1);

        var averageMonthlySavings = NetSavings.averageMonthly(lastClosedMonth, months,
                (yearMonth, types) -> movementRepository.getTotalByTypesAndMonth(
                        workspaceId, yearMonth.getYear(), yearMonth.getMonthValue(), types, normalizedSymbol));

        if (averageMonthlySavings.compareTo(BigDecimal.ZERO) <= 0) {
            return RecoveryTimeRecord.builder()
                    .monto(amount)
                    .moneda(normalizedSymbol)
                    .mesesConsiderados(months)
                    .ahorroPromedioMensual(averageMonthlySavings)
                    .recuperable(false)
                    .build();
        }

        var monthsToRecover = amount.divide(averageMonthlySavings, SCALE, RoundingMode.HALF_UP);

        return RecoveryTimeRecord.builder()
                .monto(amount)
                .moneda(normalizedSymbol)
                .mesesConsiderados(months)
                .ahorroPromedioMensual(averageMonthlySavings)
                .mesesParaRecuperar(monthsToRecover)
                .recuperable(true)
                .build();
    }
}
