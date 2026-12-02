package api.m2.movements.domain.category;

import java.util.List;
import java.util.Optional;

public interface CategoryRuleRepository {

    boolean existsByWorkspaceId(Long workspaceId);

    Optional<CategoryRule> findByWorkspaceIdAndMerchantKey(Long workspaceId, String merchantKey);

    List<CategoryRule> findByWorkspaceIdWithCategory(Long workspaceId);

    CategoryRule save(CategoryRule entity);

    List<CategoryRule> saveAll(Iterable<CategoryRule> entities);
}
