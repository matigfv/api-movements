package api.movements.application.movements;

import lombok.Builder;
import api.movements.domain.movements.CreditCycle;
import api.movements.domain.movements.MovementSearchCriteria;
import api.movements.dto.movements.MovementSearchFilterRecord;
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
        return this.merge(filter, OpenStatement.builder()
                .closingFrom(CreditCycle.closingOf(openStatement.minusMonths(1)).plusDays(1))
                .closingTo(CreditCycle.closingOf(openStatement))
                .monthFrom(month.atDay(1))
                .monthTo(month.atEndOfMonth())
                .build());
    }

    MovementSearchCriteria merge(MovementSearchFilterRecord filter, OpenStatement statement);

    @Builder
    record OpenStatement(LocalDate closingFrom, LocalDate closingTo, LocalDate monthFrom, LocalDate monthTo) { }
}
