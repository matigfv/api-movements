package api.m2.movements.application.balance;

import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.domain.settings.UserSettingKey;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.shared.exception.ExchangeRateNotFoundException;
import api.m2.movements.dto.balance.ProjectedPointRecord;
import api.m2.movements.dto.balance.ProjectionResponse;
import api.m2.movements.infrastructure.balance.datasource.jpa.MovementReportRepository;
import api.m2.movements.domain.currencies.WorkspaceCurrencyRepository;
import api.m2.movements.application.currencies.ExchangeRateResolver;
import api.m2.movements.application.currencies.ExchangeRateService;
import api.m2.movements.application.settings.UserSettingService;
import api.m2.movements.application.identity.UserService;
import api.m2.movements.application.identity.WorkspaceQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProjectionService {

    private static final int DEFAULT_TRAILING_MONTHS = 6;
    private static final int SCALE = 2;
    private static final String USD = ExchangeRateService.PIVOT_CURRENCY;
    private static final List<Integer> PROJECTION_HORIZONS_MONTHS = List.of(0, 3, 6, 12);

    private final MovementReportRepository movementRepository;
    private final WorkspaceQueryService workspaceQueryService;
    private final UserService userService;
    private final UserSettingService userSettingService;
    private final WorkspaceCurrencyRepository workspaceCurrencyRepository;
    private final ExchangeRateResolver exchangeRateResolver;
    private final Clock clock;

    public ProjectionResponse getProjection(Long workspaceId) {
        return this.getProjection(workspaceId, DEFAULT_TRAILING_MONTHS);
    }

    public ProjectionResponse getProjection(Long workspaceId, Integer trailingMonths) {
        Long userId = userService.getMe().id();
        workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, userId);

        int months = trailingMonths != null && trailingMonths > 0 ? trailingMonths : DEFAULT_TRAILING_MONTHS;

        String targetCurrency = this.resolveTargetCurrency();
        BigDecimal conversionRate = this.resolveConversionRate(targetCurrency);
        String effectiveCurrency = conversionRate != null ? targetCurrency : USD;

        BigDecimal currentBalance = this.computeCurrentBalance(workspaceId, effectiveCurrency, conversionRate);
        BigDecimal averageMonthlyNet =
                this.computeAverageMonthlyNet(workspaceId, months, effectiveCurrency, conversionRate);

        List<ProjectedPointRecord> projectedPoints = PROJECTION_HORIZONS_MONTHS.stream()
                .map(monthsOut -> ProjectedPointRecord.builder()
                        .monthsOut(monthsOut)
                        .projectedBalance(currentBalance.add(averageMonthlyNet.multiply(BigDecimal.valueOf(monthsOut)))
                                .setScale(SCALE, RoundingMode.HALF_UP))
                        .build())
                .toList();

        return ProjectionResponse.builder()
                .currentBalance(currentBalance)
                .averageMonthlyNet(averageMonthlyNet)
                .trailingMonths(months)
                .currency(effectiveCurrency)
                .projectedPoints(projectedPoints)
                .build();
    }

    private String resolveTargetCurrency() {
        try {
            Long workspaceCurrencyId = userSettingService.getByKey(UserSettingKey.DEFAULT_CURRENCY).value();
            return workspaceCurrencyRepository.findByIdFetchCurrency(workspaceCurrencyId)
                    .map(wc -> wc.getCurrency().getSymbol())
                    .orElse(USD);
        } catch (EntityNotFoundException e) {
            return USD;
        }
    }

    private BigDecimal resolveConversionRate(String targetCurrency) {
        if (USD.equalsIgnoreCase(targetCurrency)) {
            return BigDecimal.ONE;
        }
        try {
            return exchangeRateResolver.resolveRate(targetCurrency, LocalDate.now(clock));
        } catch (ExchangeRateNotFoundException e) {
            log.warn("No se pudo obtener la tasa de cambio a {}, se devuelve la proyección en USD: {}",
                    targetCurrency, e.getMessage());
            return null;
        }
    }

    private BigDecimal computeCurrentBalance(Long workspaceId, String targetCurrency, BigDecimal conversionRate) {
        BigDecimal totalIngresado = this.getTotalInTargetCurrency(
                workspaceId, MovementType.INGRESO_TYPES, targetCurrency, conversionRate);
        BigDecimal totalGastadoNeto = this.getGastoNeto(workspaceId, targetCurrency, conversionRate);
        return totalIngresado.subtract(totalGastadoNeto).setScale(SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal getGastoNeto(Long workspaceId, String targetCurrency, BigDecimal conversionRate) {
        BigDecimal gastoBruto = this.getTotalInTargetCurrency(workspaceId, MovementType.GASTO_TYPES, targetCurrency, conversionRate);
        BigDecimal reintegrado = this.getTotalInTargetCurrency(workspaceId, MovementType.REINTEGRO_TYPES, targetCurrency, conversionRate);
        return gastoBruto.subtract(reintegrado);
    }

    private BigDecimal computeAverageMonthlyNet(Long workspaceId, int trailingMonths,
                                                 String targetCurrency, BigDecimal conversionRate) {
        YearMonth lastClosedMonth = YearMonth.from(LocalDate.now(clock)).minusMonths(1);
        return NetSavings.averageMonthly(lastClosedMonth, trailingMonths, (yearMonth, types) ->
                this.getTotalInTargetCurrencyByMonth(workspaceId, yearMonth, types, targetCurrency, conversionRate));
    }

    private BigDecimal getTotalInTargetCurrency(Long workspaceId, List<String> types,
                                                 String targetCurrency, BigDecimal conversionRate) {
        if (USD.equalsIgnoreCase(targetCurrency)) {
            return movementRepository.getTotalInUsdByTypes(workspaceId, types);
        }
        BigDecimal nativeTotal = movementRepository.getTotalByTypes(workspaceId, types, targetCurrency);
        BigDecimal otherCurrenciesUsdTotal =
                movementRepository.getTotalInUsdByTypesExcludingCurrency(workspaceId, types, targetCurrency);
        return nativeTotal.add(otherCurrenciesUsdTotal.multiply(conversionRate));
    }

    private BigDecimal getTotalInTargetCurrencyByMonth(Long workspaceId, YearMonth yearMonth, List<String> types,
                                                         String targetCurrency, BigDecimal conversionRate) {
        int year = yearMonth.getYear();
        int month = yearMonth.getMonthValue();
        if (USD.equalsIgnoreCase(targetCurrency)) {
            return movementRepository.getTotalInUsdByTypesAndMonth(workspaceId, year, month, types);
        }
        BigDecimal nativeTotal =
                movementRepository.getTotalByTypesAndMonth(workspaceId, year, month, types, targetCurrency);
        BigDecimal otherCurrenciesUsdTotal = movementRepository.getTotalInUsdByTypesAndMonthExcludingCurrency(
                workspaceId, year, month, types, targetCurrency);
        return nativeTotal.add(otherCurrenciesUsdTotal.multiply(conversionRate));
    }
}
