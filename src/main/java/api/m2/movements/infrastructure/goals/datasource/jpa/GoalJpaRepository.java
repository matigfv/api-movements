package api.m2.movements.infrastructure.goals.datasource.jpa;

import api.m2.movements.domain.goals.Goal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface GoalJpaRepository extends JpaRepository<Goal, Long> {

    @Query("""
            SELECT g FROM Goal g
            JOIN FETCH g.currency
            WHERE g.workspaceId = :workspaceId
            ORDER BY g.createdAt DESC
            """)
    List<Goal> findByWorkspaceId(@Param("workspaceId") Long workspaceId);
}
