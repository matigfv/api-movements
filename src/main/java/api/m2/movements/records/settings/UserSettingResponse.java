package api.m2.movements.records.settings;

import lombok.Builder;
import api.m2.movements.enums.UserSettingKey;

@Builder
public record UserSettingResponse(UserSettingKey key, Long value) {
}
