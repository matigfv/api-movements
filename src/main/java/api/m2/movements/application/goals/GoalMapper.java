package api.m2.movements.application.goals;

import api.m2.movements.domain.goals.Goal;
import api.m2.movements.domain.currencies.Currency;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.dto.currencies.CurrencyRecord;
import api.m2.movements.dto.goals.GoalRecord;
import api.m2.movements.dto.goals.GoalToAdd;
import api.m2.movements.infrastructure.currencies.CurrencyRepository;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface GoalMapper {

    BigDecimal HUNDRED = new BigDecimal("100");

    @Mapping(target = "currency", source = "goalToAdd.currency", qualifiedByName = "mapCurrency")
    @Mapping(target = "currentAmount", ignore = true)
    Goal toEntity(GoalToAdd goalToAdd, @Context CurrencyRepository currencyRepository);

    @Named("mapCurrency")
    default Currency mapCurrency(String symbol, @Context CurrencyRepository currencyRepository) {
        if (symbol == null) {
            return null;
        }
        return currencyRepository.findBySymbol(symbol)
                .orElseThrow(() -> new EntityNotFoundException("Moneda no encontrada: " + symbol));
    }

    default GoalRecord toRecord(Goal goal) {
        if (goal == null) {
            return null;
        }
        return GoalRecord.builder()
                .id(goal.getId())
                .workspaceId(goal.getWorkspaceId())
                .name(goal.getName())
                .targetAmount(goal.getTargetAmount())
                .currentAmount(goal.getCurrentAmount())
                .currency(CurrencyRecord.builder()
                        .symbol(goal.getCurrency().getSymbol())
                        .id(goal.getCurrency().getId())
                        .build())
                .targetDate(goal.getTargetDate())
                .progressPercent(this.computeProgressPercent(goal))
                .createdAt(goal.getCreatedAt())
                .build();
    }

    default BigDecimal computeProgressPercent(Goal goal) {
        if (goal.getTargetAmount() == null || goal.getTargetAmount().compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal percent = goal.getCurrentAmount()
                .multiply(HUNDRED)
                .divide(goal.getTargetAmount(), 2, RoundingMode.HALF_UP);
        return percent.min(HUNDRED);
    }
}
