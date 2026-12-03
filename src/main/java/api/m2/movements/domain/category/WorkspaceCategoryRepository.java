package api.m2.movements.domain.category;

import java.util.List;
import java.util.Optional;

public interface WorkspaceCategoryRepository {

    void mergeInto(Long sourceId, Long targetId);

    Optional<WorkspaceCategory> findById(Long id);

    Optional<WorkspaceCategory> findByWorkspaceIdAndCategoryId(Long workspaceId, Long categoryId);

    List<WorkspaceCategory> findByWorkspaceIdAndIsActiveTrue(Long workspaceId);

    WorkspaceCategory save(WorkspaceCategory entity);
}
