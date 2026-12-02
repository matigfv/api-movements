package api.m2.movements.application.income;

import api.m2.movements.shared.util.SingleExecution;
import api.m2.movements.application.settings.UserSettingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class RecurringIncomeJob {

    private final SingleExecution execution = new SingleExecution();

    private final UserSettingService userSettingService;
    private final IncomeMovementService incomeMovementService;

    @Scheduled(cron = "0 0 6 1 * *")
    public void generateRecurringIncomes() {
        if (!execution.runIfIdle(this::generate)) {
            log.warn("Ingresos recurrentes: ya hay una ejecución en curso, se omite esta");
        }
    }

    private void generate() {
        List<Long> userIds = userSettingService.getUsersWithAutoIncomeEnabled();
        log.info("Generando ingresos recurrentes para {} usuarios", userIds.size());

        int totalMovements = 0;
        for (Long userId : userIds) {
            try {
                int count = incomeMovementService.generateRecurringIncomeForUser(userId);
                totalMovements += count;
            } catch (Exception e) {
                log.error("Error generando ingresos para usuario {}: {}",
                        userId, e.getMessage(), e);
            }
        }

        log.info("Ingresos recurrentes generados: {} movimientos para {} usuarios",
                totalMovements, userIds.size());
    }
}
