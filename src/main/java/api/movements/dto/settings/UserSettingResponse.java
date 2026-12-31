package api.movements.dto.settings;

import lombok.Builder;
import api.movements.domain.settings.UserSettingKey;

@Builder
public record UserSettingResponse(UserSettingKey key, Long value) {
}
