package api.m2.movements.application.gamification;

import api.m2.movements.domain.gamification.Badge;
import api.m2.movements.domain.budgets.Budget;
import api.m2.movements.domain.gamification.BadgeType;
import api.m2.movements.domain.notifications.NotificationSeverity;
import api.m2.movements.dto.gamification.BadgeRecord;
import api.m2.movements.infrastructure.gamification.BadgeRepository;
import api.m2.movements.infrastructure.budgets.BudgetRepository;
import api.m2.movements.application.notifications.NotificationService;
import api.m2.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class BudgetBadgeService {

    private final BudgetRepository budgetRepository;
    private final BadgeRepository badgeRepository;
    private final NotificationService notificationService;
    private final WorkspaceContextService workspaceContextService;

    @Transactional
    public void evaluateClosedPeriod(Long workspaceId, int year, int month) {
        budgetRepository.findByWorkspaceAndPeriod(workspaceId, year, month).stream()
                .filter(budget -> budget.getCategory() != null)
                .filter(budget -> budget.getYear() == null || budget.getMonth() != null)
                .forEach(budget -> this.evaluateBudget(budget, year, month));
    }

    @Transactional(readOnly = true)
    public List<BadgeRecord> getBadges() {
        Long workspaceId = workspaceContextService.getActiveWorkspaceId();
        return badgeRepository.findByWorkspaceIdOrderByEarnedAtDesc(workspaceId).stream()
                .map(this::toRecord)
                .toList();
    }

    private void evaluateBudget(Budget budget, int year, int month) {
        Long categoryId = budget.getCategory().getId();
        if (badgeRepository.existsByWorkspaceIdAndCategoryIdAndYearAndMonthAndType(
                budget.getWorkspaceId(), categoryId, year, month, BadgeType.BUDGET_MET)) {
            return;
        }

        BigDecimal spent = this.resolveSpent(budget, year, month);
        if (spent.compareTo(budget.getAmount()) > 0) {
            return;
        }

        Badge badge = Badge.builder()
                .workspaceId(budget.getWorkspaceId())
                .category(budget.getCategory())
                .type(BadgeType.BUDGET_MET)
                .year(year)
                .month(month)
                .build();
        badgeRepository.save(badge);

        notificationService.publish(budget.getWorkspaceId(), "¡Presupuesto cumplido!",
                budget.getCategory().getDescription() + " — te mantuviste dentro del límite en " + month + "/" + year,
                NotificationSeverity.SUCCESS);
        log.info("Badge BUDGET_MET otorgado: workspace={}, categoria={}, período={}/{}",
                budget.getWorkspaceId(), categoryId, month, year);
    }

    private BigDecimal resolveSpent(Budget budget, int year, int month) {
        String categoryDescription = budget.getCategory().getDescription();
        String currencySymbol = budget.getCurrency().getSymbol();
        BigDecimal result = (budget.getYear() != null && budget.getMonth() == null)
                ? budgetRepository.sumSpentByCategoryAndYear(
                        budget.getWorkspaceId(), categoryDescription, currencySymbol, budget.getYear())
                : budgetRepository.sumSpentByCategoryAndPeriod(
                        budget.getWorkspaceId(), categoryDescription, currencySymbol, year, month);
        return result != null ? result : BigDecimal.ZERO;
    }

    private BadgeRecord toRecord(Badge badge) {
        return BadgeRecord.builder()
                .id(badge.getId())
                .categoryDescription(badge.getCategory() == null ? null : badge.getCategory().getDescription())
                .type(badge.getType())
                .year(badge.getYear())
                .month(badge.getMonth())
                .earnedAt(badge.getEarnedAt())
                .build();
    }
}
