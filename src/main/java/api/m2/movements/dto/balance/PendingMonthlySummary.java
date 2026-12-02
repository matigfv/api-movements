package api.m2.movements.dto.balance;

import lombok.Builder;
@Builder
public record PendingMonthlySummary(int year, int month) {
}
