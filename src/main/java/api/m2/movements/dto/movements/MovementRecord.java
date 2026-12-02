package api.m2.movements.dto.movements;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import api.m2.movements.dto.category.CategoryRecord;
import api.m2.movements.dto.currencies.CurrencyRecord;
import api.m2.movements.dto.identity.UserBaseRecord;
import api.m2.movements.dto.identity.WorkspaceBaseRecord;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RegisterReflectionForBinding
@Builder
public record MovementRecord(Long id,
                             BigDecimal amount,
                             String description,
                             LocalDate date,
                             LocalDateTime createdAt,
                             LocalDateTime updatedAt,
                             List<CategoryRecord> categories,
                             CurrencyRecord currency,
                             String bank,
                             String type,
                             Integer cuotaActual,
                             Integer cuotasTotales,
                             LocalDate lastCreditPayment,
                             Metadata metadata,
                             List<MovementItemDto> items,
                             LocalDate statementClosing) {

    @RegisterReflectionForBinding
    @Builder
    public record Metadata(UserBaseRecord owner,
                            WorkspaceBaseRecord workspace,
                            BigDecimal exchangeRate,
                            BigDecimal amountUsd) {
    }
}
