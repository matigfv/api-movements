package api.m2.movements.infrastructure.gamification;

import api.m2.movements.domain.gamification.UserStreak;
import api.m2.movements.domain.gamification.UserStreakRepository;
import api.m2.movements.infrastructure.gamification.datasource.jpa.UserStreakJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaUserStreakRepository implements UserStreakRepository {

    private final UserStreakJpaRepository jpa;

    @Override
    public Optional<UserStreak> findByUserIdAndWorkspaceId(Long userId, Long workspaceId) {
        return this.jpa.findByUserIdAndWorkspaceId(userId, workspaceId);
    }

    @Override
    public UserStreak save(UserStreak entity) {
        return this.jpa.save(entity);
    }
}
