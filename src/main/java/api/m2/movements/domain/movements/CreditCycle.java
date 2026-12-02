package api.m2.movements.domain.movements;

import api.m2.movements.shared.exception.BusinessException;

import java.time.LocalDate;
import java.time.YearMonth;

public enum CreditCycle {
    ONE_MONTH(0L),
    CLOSING(1L);

    private static final int DAYS_BACK_FROM_MONDAY_OR_SUNDAY = 3;
    private static final int DAYS_BACK_FROM_SATURDAY = 2;
    private static final int DAYS_BACK_OTHERWISE = 1;

    private final long settingValue;

    CreditCycle(long settingValue) {
        this.settingValue = settingValue;
    }

    public long settingValue() {
        return settingValue;
    }

    public static CreditCycle fromSettingValue(Long value) {
        for (CreditCycle cycle : values()) {
            if (value != null && cycle.settingValue == value) {
                return cycle;
            }
        }
        throw new BusinessException("Valor inválido para el ciclo de tarjeta de crédito: " + value);
    }

    public YearMonth statementMonth(LocalDate purchaseDate) {
        var month = YearMonth.from(purchaseDate);
        if (this == ONE_MONTH || !purchaseDate.isAfter(closingOf(month))) {
            return month;
        }
        return month.plusMonths(1);
    }

    public LocalDate closingDate(LocalDate purchaseDate) {
        return this == ONE_MONTH ? null : closingOf(this.statementMonth(purchaseDate));
    }

    public static LocalDate closingOf(YearMonth month) {
        var lastDay = month.atEndOfMonth();
        int daysBack = switch (lastDay.getDayOfWeek()) {
            case MONDAY, SUNDAY -> DAYS_BACK_FROM_MONDAY_OR_SUNDAY;
            case SATURDAY -> DAYS_BACK_FROM_SATURDAY;
            default -> DAYS_BACK_OTHERWISE;
        };
        return lastDay.minusDays(daysBack);
    }
}
