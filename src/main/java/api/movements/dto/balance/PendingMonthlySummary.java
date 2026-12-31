package api.movements.dto.balance;

import lombok.Builder;
@Builder
public record PendingMonthlySummary(int year, int month) {
}
