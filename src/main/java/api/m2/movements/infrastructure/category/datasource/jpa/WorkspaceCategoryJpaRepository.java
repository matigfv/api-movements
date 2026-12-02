package api.m2.movements.infrastructure.category.datasource.jpa;

import api.m2.movements.domain.category.WorkspaceCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WorkspaceCategoryJpaRepository extends JpaRepository<WorkspaceCategory, Long> {

    @Query("SELECT wc FROM WorkspaceCategory wc "
            + "JOIN FETCH wc.category "
            + "WHERE wc.workspaceId = :workspaceId AND wc.isActive = true")
    List<WorkspaceCategory> findByWorkspaceIdAndIsActiveTrue(@Param("workspaceId") Long workspaceId);

    Optional<WorkspaceCategory> findByWorkspaceIdAndCategoryId(Long workspaceId, Long categoryId);
}
