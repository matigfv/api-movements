package api.m2.movements.application.movements;

import api.m2.movements.domain.movements.CreditCycle;
import api.m2.movements.domain.settings.UserSettingKey;
import api.m2.movements.infrastructure.movements.MovementRepository;
import api.m2.movements.infrastructure.settings.UserSettingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CreditCycleService {

    private final UserSettingRepository userSettingRepository;
    private final MovementRepository movementRepository;

    @Transactional(readOnly = true)
    public CreditCycle cycleOf(Long userId) {
        return userSettingRepository.findByUserIdAndSettingKey(userId, UserSettingKey.CREDIT_STATEMENT_MODE)
                .map(setting -> CreditCycle.fromSettingValue(setting.getSettingValue()))
                .orElse(CreditCycle.CLOSING);
    }

    @Transactional
    public void applyToExistingMovements(Long userId, CreditCycle cycle) {
        int updated = movementRepository.updateCreditCycleByOwner(userId, cycle);
        log.info("Ciclo de tarjeta {} aplicado a {} movimientos del usuario {}", cycle, updated, userId);
    }
}
