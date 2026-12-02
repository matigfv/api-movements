package api.m2.movements.domain.balance;

public interface MonthlySummarySeenRepository {

    boolean existsByWorkspaceIdAndUserIdAndYearAndMonth(Long workspaceId, Long userId, Integer year, Integer month);

    MonthlySummarySeen save(MonthlySummarySeen entity);
}
