package api.m2.movements.domain.goals;

import java.util.List;
import java.util.Optional;

public interface GoalRepository {

    void deleteById(Long id);

    boolean existsById(Long id);

    Optional<Goal> findById(Long id);

    List<Goal> findByWorkspaceId(Long workspaceId);

    Goal save(Goal entity);
}
