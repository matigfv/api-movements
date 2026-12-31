package api.movements.infrastructure.identity;

import api.movements.dto.identity.ServiceHeartbeat;
import api.movements.shared.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.info.BuildProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@RegisterReflectionForBinding(ServiceHeartbeat.class)
public class ServiceHeartbeatPublisher {
    private final RabbitTemplate rabbitTemplate;
    private final HealthEndpoint healthEndpoint;
    private final BuildProperties buildProperties;

    @Scheduled(initialDelay = 5_000, fixedDelay = 15_000)
    public void publish() {
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.IDENTITY_TOPIC_EXCHANGE, RabbitConfig.ROUTING_KEY_HEARTBEAT,
                    ServiceHeartbeat.builder()
                            .name(buildProperties.getName())
                            .version(buildProperties.getVersion())
                            .healthy(Status.UP.equals(healthEndpoint.health().getStatus()))
                            .build());
        } catch (AmqpException e) {
            log.warn("Could not publish the service heartbeat: {}", e.getMessage());
        }
    }
}
