package api.movements.dto.gamification;

import lombok.Builder;
import api.movements.domain.gamification.BadgeType;

import java.time.LocalDateTime;

@Builder
public record BadgeRecord(
        Long id,
        String categoryDescription,
        BadgeType type,
        int year,
        int month,
        LocalDateTime earnedAt) {
}
