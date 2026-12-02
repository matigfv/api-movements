package api.m2.movements.infrastructure.category.datasource.jpa;

import api.m2.movements.domain.category.CategoryRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CategoryRuleJpaRepository extends JpaRepository<CategoryRule, Long> {

    @Query("SELECT r FROM CategoryRule r JOIN FETCH r.category WHERE r.workspaceId = :workspaceId")
    List<CategoryRule> findByWorkspaceIdWithCategory(@Param("workspaceId") Long workspaceId);

    Optional<CategoryRule> findByWorkspaceIdAndMerchantKey(Long workspaceId, String merchantKey);

    boolean existsByWorkspaceId(Long workspaceId);
}
