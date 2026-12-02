package api.m2.movements.domain.settings;

import java.util.List;
import java.util.Optional;

public interface UserSettingRepository {

    void deleteByUserIdAndSettingKey(Long userId, UserSettingKey settingKey);

    List<UserSetting> findAllByUserId(Long userId);

    Optional<UserSetting> findByUserIdAndSettingKey(Long userId, UserSettingKey settingKey);

    List<Long> findUserIdsWithSettingEnabled(UserSettingKey key);

    UserSetting saveAndFlush(UserSetting entity);

    void upsertSetting(Long userId, String settingKey, Long settingValue);
}
