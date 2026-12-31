package api.movements.infrastructure.gamification.datasource.jpa;

import api.movements.domain.gamification.UserStreak;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserStreakJpaRepository extends JpaRepository<UserStreak, Long> {
    Optional<UserStreak> findByUserIdAndWorkspaceId(Long userId, Long workspaceId);
}
