package api.m2.movements.records.services;

import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDate;

@Builder
public record UpdateSubscriptionRecord(BigDecimal amount, String workspace, LocalDate lastPayment, String description) {
}

