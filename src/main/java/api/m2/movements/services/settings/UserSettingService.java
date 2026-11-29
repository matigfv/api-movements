package api.m2.movements.services.settings;

import api.m2.movements.clients.identity.IdentityGateway;
import api.m2.movements.entities.commons.Bank;
import api.m2.movements.entities.integrity.UserSetting;
import api.m2.movements.enums.UserSettingKey;
import api.m2.movements.exceptions.EntityNotFoundException;
import api.m2.movements.records.identity.UserMe;
import api.m2.movements.records.settings.UserSettingResponse;
import api.m2.movements.repositories.BankRepository;
import api.m2.movements.repositories.UserSettingRepository;
import api.m2.movements.services.user.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class UserSettingService {

    private final UserSettingRepository userSettingRepository;
    private final UserService userService;
    private final BankRepository bankRepository;
    private final IdentityGateway identityGateway;

    public List<UserSettingResponse> getAll() {
        Long userId = userService.getMe().id();
        return userSettingRepository.findAllByUserId(userId)
                .stream()
                .map(s -> new UserSettingResponse(s.getSettingKey(), s.getSettingValue()))
                .toList();
    }

    public UserSettingResponse getByKey(UserSettingKey key) {
        UserMe me = userService.getMe();
        if (key == UserSettingKey.DEFAULT_WORKSPACE) {
            return this.resolveDefaultWorkspaceId(me)
                    .map(id -> new UserSettingResponse(key, id))
                    .orElseThrow(() -> new EntityNotFoundException(
                            "No se encontró un default configurado para: " + key.name()));
        }
        return userSettingRepository.findByUserIdAndSettingKey(me.id(), key)
                .map(s -> new UserSettingResponse(s.getSettingKey(), s.getSettingValue()))
                .orElseThrow(() -> new EntityNotFoundException(
                        "No se encontró un default configurado para: " + key.name()));
    }

    /**
     * Default workspace of the caller. DEFAULT_WORKSPACE is owned by api-identity (per user and
     * calling app) and arrives in the cached {@code me}. A row that only exists in the local
     * {@code user_settings} table is migrated lazily: it is pushed to identity once and returned;
     * if the push fails the local value is still returned, so a request never breaks because of it.
     * The local rows and this fallback go away in phase 4, once nothing reads them anymore.
     */
    public Optional<Long> resolveDefaultWorkspaceId(UserMe me) {
        if (me.metadata() != null && me.metadata().defaultWorkspaceId() != null) {
            return Optional.of(me.metadata().defaultWorkspaceId());
        }
        Optional<Long> local = this.getDefaultWorkspaceId(me.id());
        local.ifPresent(this::pushDefaultToIdentity);
        return local;
    }

    /** Best-effort: sends the default to api-identity and evicts the cached {@code me}. A failure
     * is logged and swallowed so reads/onboarding keep working; the next read retries. */
    public void pushDefaultToIdentity(Long workspaceId) {
        try {
            identityGateway.setDefaultWorkspace(workspaceId);
            userService.evictMe();
        } catch (RuntimeException e) {
            log.warn("No se pudo migrar el workspace default {} a api-identity: {}", workspaceId, e.getMessage());
        }
    }

    @Transactional
    public UserSettingResponse upsert(UserSettingKey key, Long value) {
        Long userId = userService.getMe().id();
        if (key == UserSettingKey.DEFAULT_WORKSPACE) {
            // Identity validates membership; a rejection propagates and nothing is written locally.
            identityGateway.setDefaultWorkspace(value);
            userService.evictMe();
        }
        UserSetting setting = userSettingRepository.findByUserIdAndSettingKey(userId, key)
                .orElseGet(() -> UserSetting.builder()
                        .userId(userId)
                        .settingKey(key)
                        .build());
        setting.setSettingValue(value);
        UserSetting saved = userSettingRepository.saveAndFlush(setting);
        return new UserSettingResponse(saved.getSettingKey(), saved.getSettingValue());
    }

    @Transactional
    public void upsertForUser(Long userId, UserSettingKey key, Long value) {
        userSettingRepository.upsertSetting(userId, key.name(), value);
    }

    @Transactional
    public void deleteByKey(UserSettingKey key) {
        Long userId = userService.getMe().id();
        userSettingRepository.deleteByUserIdAndSettingKey(userId, key);
    }

    @Transactional
    public void deleteByKeyForUser(Long userId, UserSettingKey key) {
        userSettingRepository.deleteByUserIdAndSettingKey(userId, key);
    }

    public Optional<Bank> getDefaultBank(Long userId) {
        return userSettingRepository.findByUserIdAndSettingKey(userId, UserSettingKey.DEFAULT_BANK)
                .flatMap(s -> bankRepository.findById(s.getSettingValue()));
    }

    public Optional<Long> getDefaultWorkspaceId(Long userId) {
        return userSettingRepository.findByUserIdAndSettingKey(userId, UserSettingKey.DEFAULT_WORKSPACE)
                .map(UserSetting::getSettingValue);
    }

    public List<Long> getUsersWithAutoIncomeEnabled() {
        return userSettingRepository.findUserIdsWithSettingEnabled(UserSettingKey.AUTO_INCOME_ENABLED);
    }
}
