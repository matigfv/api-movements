package api.movements.unit.services

import api.movements.dto.movements.MovementRecord
import api.movements.event.movements.MovementAction
import api.movements.event.movements.MovementChangedEvent
import api.movements.infrastructure.movements.MovementAmqpPublisher
import api.movements.shared.config.RabbitConfig
import org.springframework.amqp.AmqpConnectException
import org.springframework.amqp.rabbit.core.RabbitTemplate
import spock.lang.Specification

class MovementAmqpPublisherTest extends Specification {

    RabbitTemplate rabbitTemplate = Mock(RabbitTemplate)
    MovementAmqpPublisher publisher = new MovementAmqpPublisher(rabbitTemplate)

    def event = MovementChangedEvent.builder()
            .action(MovementAction.CREATED)
            .movement(MovementRecord.builder().id(42L).build())
            .build()

    def "publish - should send the event to the movements exchange with the action as routing key"() {
        when:
        publisher.publish(event)

        then:
        1 * rabbitTemplate.convertAndSend("movements.topic", "movement.created", event)
        RabbitConfig.MOVEMENTS_TOPIC_EXCHANGE == "movements.topic"
    }

    def "publish - should not fail the request when the broker is unreachable"() {
        given:
        rabbitTemplate.convertAndSend(_, _, _) >> { throw new AmqpConnectException(new IOException("down")) }

        when:
        publisher.publish(event)

        then:
        noExceptionThrown()
    }
}
