package api.m2.movements.application.insights;

import api.m2.movements.domain.insights.InsightDirection;
import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.domain.notifications.NotificationSeverity;
import api.m2.movements.dto.movements.MovementRecord;
import api.m2.movements.infrastructure.budgets.BudgetRepository;
import api.m2.movements.application.notifications.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;

@Component
@RequiredArgsConstructor
public class InsightThresholdEventHandler {

    private final BudgetRepository budgetRepository;
    private final InsightService insightService;
    private final NotificationService notificationService;
    private final Clock clock;

    @EventListener
    @Transactional
    public void onMovementAdded(MovementRecord record) {
        if (MovementType.isMoneyIn(record.type())) {
            return;
        }
        var workspaceId = record.metadata().workspace().id();
        var year = record.date().getYear();
        var month = record.date().getMonthValue();

        var now = YearMonth.now(clock);
        if (year != now.getYear() || month != now.getMonthValue()) {
            return;
        }

        var currency = record.currency().symbol();
        record.categories().forEach(category ->
                this.checkThreshold(workspaceId, category.description(), currency, record.amount(), year, month));
    }

    private void checkThreshold(Long workspaceId, String category, String currency, BigDecimal movementAmount,
                                 int year, int month) {
        BigDecimal spentAfter = budgetRepository.sumSpentByCategoryAndPeriod(workspaceId, category, currency,
                year, month);
        spentAfter = spentAfter != null ? spentAfter : BigDecimal.ZERO;
        BigDecimal spentBefore = spentAfter.subtract(movementAmount);

        var wasFlagged = insightService.evaluateCategory(workspaceId, category, currency, spentBefore).isPresent();
        if (wasFlagged) {
            return;
        }

        insightService.evaluateCategory(workspaceId, category, currency, spentAfter).ifPresent(insight -> {
            var sign = insight.direction() == InsightDirection.ABOVE ? "+" : "-";
            notificationService.publish(workspaceId, "Gasto fuera de lo normal",
                    category + " — " + sign + insight.percentDeviation() + "% vs. promedio de 6 meses",
                    NotificationSeverity.INFO);
        });
    }
}
