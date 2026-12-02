package api.m2.movements.infrastructure.category;

import api.m2.movements.domain.category.CategoryRule;
import api.m2.movements.domain.category.CategoryRuleRepository;
import api.m2.movements.infrastructure.category.datasource.jpa.CategoryRuleJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaCategoryRuleRepository implements CategoryRuleRepository {

    private final CategoryRuleJpaRepository jpa;

    @Override
    public boolean existsByWorkspaceId(Long workspaceId) {
        return this.jpa.existsByWorkspaceId(workspaceId);
    }

    @Override
    public Optional<CategoryRule> findByWorkspaceIdAndMerchantKey(Long workspaceId, String merchantKey) {
        return this.jpa.findByWorkspaceIdAndMerchantKey(workspaceId, merchantKey);
    }

    @Override
    public List<CategoryRule> findByWorkspaceIdWithCategory(Long workspaceId) {
        return this.jpa.findByWorkspaceIdWithCategory(workspaceId);
    }

    @Override
    public CategoryRule save(CategoryRule entity) {
        return this.jpa.save(entity);
    }

    @Override
    public List<CategoryRule> saveAll(Iterable<CategoryRule> entities) {
        return this.jpa.saveAll(entities);
    }
}
