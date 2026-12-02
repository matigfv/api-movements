package api.m2.movements.infrastructure.gamification.datasource.jpa;

import api.m2.movements.domain.gamification.UserStreak;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserStreakJpaRepository extends JpaRepository<UserStreak, Long> {
    Optional<UserStreak> findByUserIdAndWorkspaceId(Long userId, Long workspaceId);
}
