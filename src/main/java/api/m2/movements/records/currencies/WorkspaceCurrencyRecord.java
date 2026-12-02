package api.m2.movements.records.currencies;

import lombok.Builder;
@Builder
public record WorkspaceCurrencyRecord(
        Long id,
        String symbol,
        String description,
        boolean isDeletable
) {
}
