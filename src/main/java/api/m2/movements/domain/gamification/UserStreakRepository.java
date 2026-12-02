package api.m2.movements.domain.gamification;

import java.util.Optional;

public interface UserStreakRepository {

    Optional<UserStreak> findByUserIdAndWorkspaceId(Long userId, Long workspaceId);

    UserStreak save(UserStreak entity);
}
