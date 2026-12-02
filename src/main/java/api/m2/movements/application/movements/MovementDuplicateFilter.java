package api.m2.movements.application.movements;

import lombok.Builder;
import api.m2.movements.domain.movements.Movement;
import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.infrastructure.movements.MovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class MovementDuplicateFilter {

    private final MovementRepository movementRepository;

    public List<Movement> filterNew(List<Movement> candidates, Long workspaceId) {
        if (candidates.isEmpty()) {
            return candidates;
        }
        var from = candidates.stream().map(Movement::getDate).min(Comparator.naturalOrder()).orElseThrow();
        var to = candidates.stream().map(Movement::getDate).max(Comparator.naturalOrder()).orElseThrow();

        Map<DuplicateKey, Integer> existing = new HashMap<>();
        movementRepository.findByWorkspaceIdAndDateBetween(workspaceId, from, to)
                .forEach(movement -> existing.merge(this.keyOf(movement), 1, Integer::sum));

        var result = new ArrayList<Movement>();
        for (Movement candidate : candidates) {
            var key = this.keyOf(candidate);
            int remaining = existing.getOrDefault(key, 0);
            if (remaining > 0) {
                existing.put(key, remaining - 1);
            } else {
                result.add(candidate);
            }
        }
        return result;
    }

    private DuplicateKey keyOf(Movement movement) {
        return DuplicateKey.builder()
                .date(movement.getDate())
                .amount(movement.getAmount().stripTrailingZeros())
                .type(movement.getType())
                .bankId(movement.getBank() == null ? null : movement.getBank().getId())
                .currencyId(movement.getCurrency() == null ? null : movement.getCurrency().getId())
                .build();
    }

    @Builder
    private record DuplicateKey(LocalDate date, BigDecimal amount, MovementType type, Long bankId, Long currencyId) {
    }
}
