package api.m2.movements.records.balance;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record RecoveryTimeRecord(
        BigDecimal monto,
        String moneda,
        Integer mesesConsiderados,
        BigDecimal ahorroPromedioMensual,
        BigDecimal mesesParaRecuperar,
        boolean recuperable
) {
}
