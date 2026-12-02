package api.m2.movements.application.gamification;

import api.m2.movements.domain.gamification.UserStreak;
import api.m2.movements.dto.gamification.StreakRecord;
import api.m2.movements.infrastructure.gamification.UserStreakRepository;
import api.m2.movements.application.identity.UserService;
import api.m2.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class StreakService {

    private final UserStreakRepository userStreakRepository;
    private final UserService userService;
    private final WorkspaceContextService workspaceContextService;

    @Transactional(readOnly = true)
    public StreakRecord getStreak() {
        Long userId = userService.getMe().id();
        Long workspaceId = workspaceContextService.getActiveWorkspaceId();

        return userStreakRepository.findByUserIdAndWorkspaceId(userId, workspaceId)
                .map(this::toRecord)
                .orElse(StreakRecord.builder().currentStreak(0).longestStreak(0).build());
    }

    @Transactional
    public void recordActivity(Long userId, Long workspaceId, LocalDate activityDate) {
        var streak = userStreakRepository.findByUserIdAndWorkspaceId(userId, workspaceId)
                .orElseGet(() -> UserStreak.builder().userId(userId).workspaceId(workspaceId).build());

        if (streak.getLastActivityDate() != null && !activityDate.isAfter(streak.getLastActivityDate())) {
            return;
        }

        long gapDays = streak.getLastActivityDate() == null
                ? -1
                : ChronoUnit.DAYS.between(streak.getLastActivityDate(), activityDate);

        int newStreak = gapDays == 1 ? streak.getCurrentStreak() + 1 : 1;

        streak.setCurrentStreak(newStreak);
        streak.setLongestStreak(Math.max(streak.getLongestStreak(), newStreak));
        streak.setLastActivityDate(activityDate);

        userStreakRepository.save(streak);
        log.debug("Racha actualizada: usuario={}, workspace={}, actual={}, record={}",
                userId, workspaceId, newStreak, streak.getLongestStreak());
    }

    private StreakRecord toRecord(UserStreak streak) {
        boolean broken = streak.getLastActivityDate() == null
                || ChronoUnit.DAYS.between(streak.getLastActivityDate(), LocalDate.now()) > 1;
        int effectiveCurrent = broken ? 0 : streak.getCurrentStreak();
        return StreakRecord.builder()
                .currentStreak(effectiveCurrent)
                .longestStreak(streak.getLongestStreak())
                .lastActivityDate(streak.getLastActivityDate())
                .build();
    }
}
