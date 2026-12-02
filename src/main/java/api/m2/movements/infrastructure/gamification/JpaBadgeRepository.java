package api.m2.movements.infrastructure.gamification;

import api.m2.movements.domain.gamification.Badge;
import api.m2.movements.domain.gamification.BadgeRepository;
import api.m2.movements.domain.gamification.BadgeType;
import api.m2.movements.infrastructure.gamification.datasource.jpa.BadgeJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class JpaBadgeRepository implements BadgeRepository {

    private final BadgeJpaRepository jpa;

    @Override
    public boolean existsByWorkspaceIdAndCategoryIdAndYearAndMonthAndType(
            Long workspaceId, Long categoryId, Integer year, Integer month, BadgeType type) {
        return this.jpa.existsByWorkspaceIdAndCategoryIdAndYearAndMonthAndType(workspaceId, categoryId, year, month, type);
    }

    @Override
    public List<Badge> findByWorkspaceIdOrderByEarnedAtDesc(Long workspaceId) {
        return this.jpa.findByWorkspaceIdOrderByEarnedAtDesc(workspaceId);
    }

    @Override
    public Badge save(Badge entity) {
        return this.jpa.save(entity);
    }
}
