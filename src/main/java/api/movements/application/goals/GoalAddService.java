package api.movements.application.goals;

import api.movements.shared.membership.RequiresMembership;
import api.movements.domain.goals.Goal;
import api.movements.shared.membership.MembershipDomain;
import api.movements.domain.notifications.NotificationSeverity;
import api.movements.shared.exception.EntityNotFoundException;
import api.movements.dto.goals.GoalContribution;
import api.movements.dto.goals.GoalRecord;
import api.movements.dto.goals.GoalToAdd;
import api.movements.dto.goals.GoalToUpdate;
import api.movements.domain.currencies.CurrencyRepository;
import api.movements.domain.goals.GoalRepository;
import api.movements.application.currencies.WorkspaceCurrencyService;
import api.movements.application.notifications.NotificationService;
import api.movements.application.identity.WorkspaceQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@Slf4j
@RequiredArgsConstructor
public class GoalAddService {

    private final GoalRepository goalRepository;
    private final GoalMapper goalMapper;
    private final CurrencyRepository currencyRepository;
    private final WorkspaceCurrencyService workspaceCurrencyService;
    private final WorkspaceQueryService workspaceQueryService;
    private final NotificationService notificationService;

    @Transactional
    public GoalRecord save(@Valid GoalToAdd dto) {
        workspaceQueryService.verifyCanWrite(dto.workspaceId());

        var goal = goalMapper.toEntity(dto, currencyRepository);
        goal.setWorkspaceId(dto.workspaceId());
        goal.setCurrentAmount(BigDecimal.ZERO);
        workspaceCurrencyService.ensureCurrencyInWorkspace(dto.workspaceId(), goal.getCurrency());

        var saved = goalRepository.save(goal);
        log.debug("Meta de ahorro creada: workspaceId={}, name={}", dto.workspaceId(), dto.name());
        return goalMapper.toRecord(saved);
    }

    @Transactional
    @RequiresMembership(domain = MembershipDomain.GOAL, idParamIndex = 1)
    public GoalRecord update(@Valid GoalToUpdate dto, Long id) {
        var goal = this.findOrThrow(id);

        if (dto.name() != null) {
            goal.setName(dto.name());
        }
        if (dto.targetAmount() != null) {
            goal.setTargetAmount(dto.targetAmount());
        }
        goal.setTargetDate(dto.targetDate());

        var saved = goalRepository.save(goal);
        return goalMapper.toRecord(saved);
    }

    @Transactional
    @RequiresMembership(domain = MembershipDomain.GOAL, idParamIndex = 1)
    public GoalRecord contribute(@Valid GoalContribution dto, Long id) {
        var goal = this.findOrThrow(id);
        var amountBefore = goal.getCurrentAmount();
        var amountAfter = amountBefore.add(dto.amount());
        goal.setCurrentAmount(amountAfter);

        var saved = goalRepository.save(goal);
        log.debug("Contribución registrada en meta {}: +{}", id, dto.amount());

        if (amountBefore.compareTo(goal.getTargetAmount()) < 0 && amountAfter.compareTo(goal.getTargetAmount()) >= 0) {
            notificationService.publish(goal.getWorkspaceId(), "¡Meta de ahorro alcanzada!",
                    goal.getName() + " — $" + amountAfter + "/$" + goal.getTargetAmount(),
                    NotificationSeverity.SUCCESS);
        }

        return goalMapper.toRecord(saved);
    }

    @Transactional
    @RequiresMembership(domain = MembershipDomain.GOAL)
    public void delete(Long id) {
        if (!goalRepository.existsById(id)) {
            throw new EntityNotFoundException("Meta de ahorro no encontrada: " + id);
        }
        goalRepository.deleteById(id);
    }

    private Goal findOrThrow(Long id) {
        return goalRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Meta de ahorro no encontrada: " + id));
    }
}
