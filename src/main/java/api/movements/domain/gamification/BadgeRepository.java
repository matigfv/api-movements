package api.movements.domain.gamification;

import java.util.List;

public interface BadgeRepository {

    boolean existsByWorkspaceIdAndCategoryIdAndYearAndMonthAndType(Long workspaceId, Long categoryId, Integer year, Integer month, BadgeType type);

    List<Badge> findByWorkspaceIdOrderByEarnedAtDesc(Long workspaceId);

    Badge save(Badge entity);
}
