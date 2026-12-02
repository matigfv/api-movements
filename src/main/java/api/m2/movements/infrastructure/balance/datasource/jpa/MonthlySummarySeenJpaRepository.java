package api.m2.movements.infrastructure.balance.datasource.jpa;

import api.m2.movements.domain.balance.MonthlySummarySeen;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonthlySummarySeenJpaRepository extends JpaRepository<MonthlySummarySeen, Long> {

    boolean existsByWorkspaceIdAndUserIdAndYearAndMonth(Long workspaceId, Long userId, Integer year, Integer month);
}
