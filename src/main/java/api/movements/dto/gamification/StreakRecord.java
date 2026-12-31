package api.movements.dto.gamification;

import lombok.Builder;
import java.time.LocalDate;

@Builder
public record StreakRecord(
        int currentStreak,
        int longestStreak,
        LocalDate lastActivityDate) {
}
