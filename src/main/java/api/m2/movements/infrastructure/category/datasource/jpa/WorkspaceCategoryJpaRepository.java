package api.m2.movements.infrastructure.category.datasource.jpa;

import org.springframework.data.jpa.repository.Modifying;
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

    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE IGNORE movement_categories SET workspace_category_id = :targetId WHERE workspace_category_id = :sourceId",
            nativeQuery = true)
    void moveMovements(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);

    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM movement_categories WHERE workspace_category_id = :sourceId",
            nativeQuery = true)
    void deleteMovementLinks(@Param("sourceId") Long sourceId);

    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE IGNORE budget SET workspace_category_id = :targetId WHERE workspace_category_id = :sourceId",
            nativeQuery = true)
    void moveBudgets(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);

    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM budget WHERE workspace_category_id = :sourceId",
            nativeQuery = true)
    void deleteBudgets(@Param("sourceId") Long sourceId);

    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE category_rule SET workspace_category_id = :targetId WHERE workspace_category_id = :sourceId",
            nativeQuery = true)
    void moveRules(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);

    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE IGNORE badges SET workspace_category_id = :targetId WHERE workspace_category_id = :sourceId",
            nativeQuery = true)
    void moveBadges(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);

    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM badges WHERE workspace_category_id = :sourceId",
            nativeQuery = true)
    void deleteBadges(@Param("sourceId") Long sourceId);

    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM workspace_categories WHERE id = :sourceId",
            nativeQuery = true)
    void deleteRowById(@Param("sourceId") Long sourceId);
}
