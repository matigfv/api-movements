package api.m2.movements.application.settings;

import api.m2.movements.dto.identity.SetDefaultWorkspaceRequest;
import api.m2.movements.infrastructure.identity.IdentityClient;
import api.m2.movements.domain.banks.Bank;
import api.m2.movements.domain.settings.UserSetting;
import api.m2.movements.domain.movements.CreditCycle;
import api.m2.movements.domain.settings.UserSettingKey;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.dto.identity.UserMe;
import api.m2.movements.dto.settings.UserSettingResponse;
import api.m2.movements.domain.banks.BankRepository;
import api.m2.movements.domain.settings.UserSettingRepository;
import api.m2.movements.application.movements.CreditCycleService;
import api.m2.movements.application.identity.UserService;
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
    private final IdentityClient identityClient;
    private final CreditCycleService creditCycleService;

    public List<UserSettingResponse> getAll() {
        Long userId = userService.getMe().id();
        return userSettingRepository.findAllByUserId(userId)
                .stream()
                .map(s -> UserSettingResponse.builder().key(s.getSettingKey()).value(s.getSettingValue()).build())
                .toList();
    }

    public UserSettingResponse getByKey(UserSettingKey key) {
        UserMe me = userService.getMe();
        if (key == UserSettingKey.DEFAULT_WORKSPACE) {
            return this.resolveDefaultWorkspaceId(me)
                    .map(id -> UserSettingResponse.builder().key(key).value(id).build())
                    .orElseThrow(() -> new EntityNotFoundException(
                            "No se encontró un default configurado para: " + key.name()));
        }
        return userSettingRepository.findByUserIdAndSettingKey(me.id(), key)
                .map(s -> UserSettingResponse.builder().key(s.getSettingKey()).value(s.getSettingValue()).build())
                .orElseThrow(() -> new EntityNotFoundException(
                        "No se encontró un default configurado para: " + key.name()));
    }

    public Optional<Long> resolveDefaultWorkspaceId(UserMe me) {
        if (me.metadata() != null && me.metadata().defaultWorkspaceId() != null) {
            return Optional.of(me.metadata().defaultWorkspaceId());
        }
        Optional<Long> local = this.getDefaultWorkspaceId(me.id());
        local.ifPresent(this::pushDefaultToIdentity);
        return local;
    }

    public void pushDefaultToIdentity(Long workspaceId) {
        try {
            identityClient.setDefaultWorkspace(SetDefaultWorkspaceRequest.builder().workspaceId(workspaceId).build());
            userService.evictMe();
        } catch (RuntimeException e) {
            log.warn("No se pudo migrar el workspace default {} a api-identity: {}", workspaceId, e.getMessage());
        }
    }

    @Transactional
    public UserSettingResponse upsert(UserSettingKey key, Long value) {
        Long userId = userService.getMe().id();
        if (key == UserSettingKey.DEFAULT_WORKSPACE) {
            identityClient.setDefaultWorkspace(SetDefaultWorkspaceRequest.builder().workspaceId(value).build());
            userService.evictMe();
        }
        var creditCycle = key == UserSettingKey.CREDIT_STATEMENT_MODE ? CreditCycle.fromSettingValue(value) : null;
        UserSetting setting = userSettingRepository.findByUserIdAndSettingKey(userId, key)
                .orElseGet(() -> UserSetting.builder()
                        .userId(userId)
                        .settingKey(key)
                        .build());
        setting.setSettingValue(value);
        UserSetting saved = userSettingRepository.saveAndFlush(setting);
        if (creditCycle != null) {
            creditCycleService.applyToExistingMovements(userId, creditCycle);
        }
        return UserSettingResponse.builder().key(saved.getSettingKey()).value(saved.getSettingValue()).build();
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
