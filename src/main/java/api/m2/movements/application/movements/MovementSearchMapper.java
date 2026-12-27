package api.m2.movements.application.movements;

import api.m2.movements.domain.movements.CreditCycle;
import api.m2.movements.domain.movements.MovementSearchCriteria;
import api.m2.movements.dto.movements.MovementSearchFilterRecord;
import org.mapstruct.Mapper;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;

@Mapper(componentModel = "spring")
public interface MovementSearchMapper {

    default MovementSearchCriteria toCriteria(MovementSearchFilterRecord filter, Clock clock) {
        if (!Boolean.TRUE.equals(filter.currentStatement())) {
            return this.merge(filter, null);
        }
        var today = LocalDate.now(clock);
        var openStatement = CreditCycle.CLOSING.statementMonth(today);
        var month = YearMonth.from(today);
        return this.merge(filter, new OpenStatement(
                CreditCycle.closingOf(openStatement.minusMonths(1)).plusDays(1),
                CreditCycle.closingOf(openStatement),
                month.atDay(1),
                month.atEndOfMonth()));
    }

    MovementSearchCriteria merge(MovementSearchFilterRecord filter, OpenStatement statement);

    record OpenStatement(LocalDate closingFrom, LocalDate closingTo, LocalDate monthFrom, LocalDate monthTo) { }
}
