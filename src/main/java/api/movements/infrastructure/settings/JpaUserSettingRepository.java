package api.movements.infrastructure.settings;

import api.movements.domain.settings.UserSetting;
import api.movements.domain.settings.UserSettingKey;
import api.movements.domain.settings.UserSettingRepository;
import api.movements.infrastructure.settings.datasource.jpa.UserSettingJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaUserSettingRepository implements UserSettingRepository {

    private final UserSettingJpaRepository jpa;

    @Override
    public void deleteByUserIdAndSettingKey(Long userId, UserSettingKey settingKey) {
        this.jpa.deleteByUserIdAndSettingKey(userId, settingKey);
    }

    @Override
    public List<UserSetting> findAllByUserId(Long userId) {
        return this.jpa.findAllByUserId(userId);
    }

    @Override
    public Optional<UserSetting> findByUserIdAndSettingKey(Long userId, UserSettingKey settingKey) {
        return this.jpa.findByUserIdAndSettingKey(userId, settingKey);
    }

    @Override
    public List<Long> findUserIdsWithSettingEnabled(UserSettingKey key) {
        return this.jpa.findUserIdsWithSettingEnabled(key);
    }

    @Override
    public UserSetting saveAndFlush(UserSetting entity) {
        return this.jpa.saveAndFlush(entity);
    }

    @Override
    public void upsertSetting(Long userId, String settingKey, Long settingValue) {
        this.jpa.upsertSetting(userId, settingKey, settingValue);
    }
}
