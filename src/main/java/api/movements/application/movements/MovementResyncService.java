package api.movements.application.movements;

import api.movements.domain.movements.Movement;
import api.movements.domain.movements.MovementRepository;
import api.movements.event.movements.MovementAction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class MovementResyncService {

    static final int PAGE_SIZE = 200;

    private final MovementRepository movementRepository;
    private final MovementChangePublisher changePublisher;
    private final TransactionTemplate transactionTemplate;

    public int resyncAll() {
        long lastId = 0;
        int total = 0;
        while (true) {
            long afterId = lastId;
            List<Long> ids = transactionTemplate.execute(status -> {
                var movements = movementRepository.findNextPage(afterId, PAGE_SIZE);
                movements.forEach(movement -> changePublisher.publish(MovementAction.UPDATED, movement));
                return movements.stream().map(Movement::getId).toList();
            });
            if (ids == null || ids.isEmpty()) {
                break;
            }
            lastId = ids.getLast();
            total += ids.size();
        }
        log.info("Movimientos reenviados: total={}", total);
        return total;
    }
}
