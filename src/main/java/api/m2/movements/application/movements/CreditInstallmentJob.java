package api.m2.movements.application.movements;

import api.m2.movements.shared.util.SingleExecution;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.time.ZoneOffset;

@Component
@Slf4j
@RequiredArgsConstructor
public class CreditInstallmentJob {

    private final SingleExecution execution = new SingleExecution();

    private final CreditInstallmentService creditInstallmentService;

    @Scheduled(cron = "0 30 6 1 * *")
    public void generateNextInstallments() {
        if (!execution.runIfIdle(this::generate)) {
            log.warn("Cuotas de crédito: ya hay una ejecución en curso, se omite esta");
        }
    }

    private void generate() {
        var previousMonth = YearMonth.now(ZoneOffset.UTC).minusMonths(1);
        int count = creditInstallmentService.generateNextCreditInstallments(previousMonth);
        log.info("Cuotas de crédito generadas: {} (a partir de movimientos de {})", count, previousMonth);
    }
}
