package api.m2.movements.application.gamification;

import api.m2.movements.infrastructure.movements.MovementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class BudgetBadgeJob {

    private final MovementRepository movementRepository;
    private final BudgetBadgeService budgetBadgeService;

    @Scheduled(cron = "0 0 23 L * *")
    public void evaluateClosedBudgets() {
        YearMonth target = YearMonth.now();
        int year = target.getYear();
        int month = target.getMonthValue();

        List<Long> workspaceIds = movementRepository.findDistinctWorkspaceIds();
        log.info("Evaluando badges de presupuesto cumplido para {}/{} — {} workspaces", month, year, workspaceIds.size());

        workspaceIds.forEach(workspaceId -> budgetBadgeService.evaluateClosedPeriod(workspaceId, year, month));
    }
}
