package api.m2.movements.records.balance;

import lombok.Builder;
@Builder
public record PendingMonthlySummary(int year, int month) {
}
