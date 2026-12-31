package api.movements.application.balance;

import api.movements.domain.balance.MonthlySummarySeen;
import api.movements.dto.balance.PendingMonthlySummary;
import api.movements.domain.balance.MonthlySummarySeenRepository;
import api.movements.domain.movements.MovementRepository;
import api.movements.application.identity.WorkspaceQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.YearMonth;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class MonthCloseService {

    private final MonthlySummarySeenRepository seenRepository;
    private final MovementRepository movementRepository;
    private final WorkspaceQueryService workspaceQueryService;
    private final Clock clock;

    public Optional<PendingMonthlySummary> pendingFor(Long workspaceId, Long userId) {
        YearMonth previous = YearMonth.now(clock).minusMonths(1);
        int year = previous.getYear();
        int month = previous.getMonthValue();

        if (seenRepository.existsByWorkspaceIdAndUserIdAndYearAndMonth(workspaceId, userId, year, month)) {
            return Optional.empty();
        }
        if (!movementRepository.existsByWorkspaceId(workspaceId)) {
            return Optional.empty();
        }
        return Optional.of(PendingMonthlySummary.builder().year(year).month(month).build());
    }

    @Transactional
    public void markSeen(Long workspaceId, Long userId, int year, int month) {
        workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, userId);

        if (seenRepository.existsByWorkspaceIdAndUserIdAndYearAndMonth(workspaceId, userId, year, month)) {
            return;
        }
        seenRepository.save(MonthlySummarySeen.builder()
                .workspaceId(workspaceId)
                .userId(userId)
                .year(year)
                .month(month)
                .build());
        log.info("Cierre de mes {}/{} marcado como visto — workspaceId={} userId={}", month, year, workspaceId, userId);
    }
}
