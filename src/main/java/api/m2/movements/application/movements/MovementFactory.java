package api.m2.movements.application.movements;

import api.m2.movements.dto.category.CategoryUpdateRecord;
import java.util.stream.Collectors;
import java.util.List;
import api.m2.movements.domain.movements.Movement;
import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.shared.exception.ExchangeRateNotFoundException;
import api.m2.movements.dto.movements.MovementToUpdate;
import api.m2.movements.dto.movements.MovementToAdd;
import api.m2.movements.domain.banks.BankRepository;
import api.m2.movements.application.currencies.ExchangeRateResolver;
import api.m2.movements.application.category.CategoryResolver;
import api.m2.movements.application.currencies.CurrencyResolver;
import api.m2.movements.application.identity.UserService;
import api.m2.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;

@Service
@RequiredArgsConstructor
@Slf4j
public class MovementFactory {
    private final CategoryResolver categoryResolver;
    private final CurrencyResolver currencyResolver;
    private final UserService userService;
    private final MovementMapper movementMapper;
    private final WorkspaceContextService workspaceContextService;
    private final BankRepository bankRepository;
    private final ExchangeRateResolver exchangeRateResolver;
    private final CreditCycleService creditCycleService;

    public Movement create(MovementToAdd dto) {
        var workspaceId = workspaceContextService.getActiveWritableWorkspaceId();
        return this.create(dto, workspaceId);
    }

    public Movement create(MovementToAdd dto, Long workspaceId) {
        return this.create(dto, workspaceId, userService.getMe().id());
    }

    public Movement create(MovementToAdd dto, Long workspaceId, Long ownerId) {
        var movement = movementMapper.toEntity(dto);

        movement.setWorkspaceId(workspaceId);
        movement.setCategories(new HashSet<>(categoryResolver.resolveAll(dto.categories(), workspaceId)));
        var currency = currencyResolver.resolve(dto.currency(), workspaceId);
        movement.setCurrency(currency);
        movement.setOwnerId(ownerId);
        movement.setCreditCycle(creditCycleService.cycleOf(ownerId));

        if (dto.bank() != null) {
            var bank = bankRepository.findByDescription(dto.bank())
                    .orElseThrow(() -> new EntityNotFoundException("Banco no encontrado: " + dto.bank()));
            movement.setBank(bank);
        }

        movement.setExchangeRate(this.resolveExchangeRateOrNull(currency.getSymbol(), dto.date()));
        movement.setLastCreditPayment(this.resolveLastCreditPayment(dto));

        return movement;
    }

    private LocalDate resolveLastCreditPayment(MovementToAdd dto) {
        if (dto.lastCreditPayment() != null) {
            return dto.lastCreditPayment();
        }
        if (!MovementType.CREDITO.name().equals(dto.type()) || dto.cuotaActual() == null || dto.cuotasTotales() == null) {
            return null;
        }
        return dto.date().plusMonths(dto.cuotasTotales() - dto.cuotaActual());
    }

    private BigDecimal resolveExchangeRateOrNull(String symbol, LocalDate date) {
        try {
            return exchangeRateResolver.resolveRate(symbol, date);
        } catch (ExchangeRateNotFoundException e) {
            log.warn("No se pudo resolver tasa de cambio para {} en {}, se guarda sin tasa: {}",
                    symbol, date, e.getMessage());
            return null;
        }
    }

    public void applyUpdates(MovementToUpdate dto, Movement movement) {
        if (dto.currency() != null) {
            movement.setCurrency(currencyResolver.resolve(dto.currency(), movement.getWorkspaceId()));
        }
        if (dto.categories() != null && !this.keepsCategories(dto.categories(), movement)) {
            movement.setCategories(new HashSet<>(categoryResolver.resolveAll(dto.categories(), movement.getWorkspaceId())));
        }
        if (!StringUtils.isEmpty(dto.bank())) {
            var bank = bankRepository.findByDescription(dto.bank())
                    .orElseThrow(() -> new EntityNotFoundException("Banco no encontrado: " + dto.bank()));
            movement.setBank(bank);
        }
    }

    private boolean keepsCategories(List<CategoryUpdateRecord> requested, Movement movement) {
        var current = movement.getCategories().stream()
                .map(category -> category.getDescription().toUpperCase())
                .collect(Collectors.toSet());
        return requested.stream()
                .map(category -> category.description().trim().toUpperCase())
                .collect(Collectors.toSet())
                .equals(current);
    }
}
