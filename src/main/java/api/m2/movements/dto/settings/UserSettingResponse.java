package api.m2.movements.dto.settings;

import lombok.Builder;
import api.m2.movements.domain.settings.UserSettingKey;

@Builder
public record UserSettingResponse(UserSettingKey key, Long value) {
}
