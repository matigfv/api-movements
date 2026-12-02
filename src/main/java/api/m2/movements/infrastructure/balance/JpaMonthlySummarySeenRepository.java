package api.m2.movements.infrastructure.balance;

import api.m2.movements.domain.balance.MonthlySummarySeen;
import api.m2.movements.domain.balance.MonthlySummarySeenRepository;
import api.m2.movements.infrastructure.balance.datasource.jpa.MonthlySummarySeenJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JpaMonthlySummarySeenRepository implements MonthlySummarySeenRepository {

    private final MonthlySummarySeenJpaRepository jpa;

    @Override
    public boolean existsByWorkspaceIdAndUserIdAndYearAndMonth(Long workspaceId, Long userId, Integer year, Integer month) {
        return this.jpa.existsByWorkspaceIdAndUserIdAndYearAndMonth(workspaceId, userId, year, month);
    }

    @Override
    public MonthlySummarySeen save(MonthlySummarySeen entity) {
        return this.jpa.save(entity);
    }
}
