package api.m2.movements.infrastructure.category;

import api.m2.movements.domain.category.WorkspaceCategory;
import api.m2.movements.domain.category.WorkspaceCategoryRepository;
import api.m2.movements.infrastructure.category.datasource.jpa.WorkspaceCategoryJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaWorkspaceCategoryRepository implements WorkspaceCategoryRepository {

    private final WorkspaceCategoryJpaRepository jpa;

    @Override
    public void mergeInto(Long sourceId, Long targetId) {
        this.jpa.moveMovements(sourceId, targetId);
        this.jpa.deleteMovementLinks(sourceId);
        this.jpa.moveBudgets(sourceId, targetId);
        this.jpa.deleteBudgets(sourceId);
        this.jpa.moveRules(sourceId, targetId);
        this.jpa.moveBadges(sourceId, targetId);
        this.jpa.deleteBadges(sourceId);
        this.jpa.deleteRowById(sourceId);
    }

    @Override
    public Optional<WorkspaceCategory> findById(Long id) {
        return this.jpa.findById(id);
    }

    @Override
    public Optional<WorkspaceCategory> findByWorkspaceIdAndCategoryId(Long workspaceId, Long categoryId) {
        return this.jpa.findByWorkspaceIdAndCategoryId(workspaceId, categoryId);
    }

    @Override
    public List<WorkspaceCategory> findByWorkspaceIdAndIsActiveTrue(Long workspaceId) {
        return this.jpa.findByWorkspaceIdAndIsActiveTrue(workspaceId);
    }

    @Override
    public WorkspaceCategory save(WorkspaceCategory entity) {
        return this.jpa.save(entity);
    }
}
