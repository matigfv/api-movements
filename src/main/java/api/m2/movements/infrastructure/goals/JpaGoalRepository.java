package api.m2.movements.infrastructure.goals;

import api.m2.movements.domain.goals.Goal;
import api.m2.movements.domain.goals.GoalRepository;
import api.m2.movements.infrastructure.goals.datasource.jpa.GoalJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaGoalRepository implements GoalRepository {

    private final GoalJpaRepository jpa;

    @Override
    public void deleteById(Long id) {
        this.jpa.deleteById(id);
    }

    @Override
    public boolean existsById(Long id) {
        return this.jpa.existsById(id);
    }

    @Override
    public Optional<Goal> findById(Long id) {
        return this.jpa.findById(id);
    }

    @Override
    public List<Goal> findByWorkspaceId(Long workspaceId) {
        return this.jpa.findByWorkspaceId(workspaceId);
    }

    @Override
    public Goal save(Goal entity) {
        return this.jpa.save(entity);
    }
}
