package api.m2.movements.domain.movements;

import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

@Builder
public record MovementSearchCriteria(
        List<MovementType> type,
        List<String> currency,
        List<String> bank,
        List<String> categories,
        String description,
        LocalDate dateFrom,
        LocalDate dateTO,
        Boolean isLive,
        Boolean currentStatement,
        LocalDate closingFrom,
        LocalDate closingTo,
        LocalDate monthFrom,
        LocalDate monthTo
) { }
