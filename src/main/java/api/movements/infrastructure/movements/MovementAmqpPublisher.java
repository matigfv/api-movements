package api.movements.infrastructure.movements;

import api.movements.event.movements.MovementChangedEvent;
import api.movements.shared.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
@Slf4j
@RequiredArgsConstructor
public class MovementAmqpPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(MovementChangedEvent event) {
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.MOVEMENTS_TOPIC_EXCHANGE, event.action().routingKey(), event);
        } catch (AmqpException e) {
            log.warn("No se pudo publicar el movimiento {} ({}): {}", event.movement().id(), event.action(), e.getMessage());
        }
    }
}
