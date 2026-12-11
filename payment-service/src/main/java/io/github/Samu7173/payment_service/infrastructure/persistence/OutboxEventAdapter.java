package io.github.Samu7173.payment_service.infrastructure.persistence;

import io.github.Samu7173.payment_service.domain.event.PaymentCreated;
import io.github.Samu7173.payment_service.infrastructure.messaging.PaymentCreatedMessage;
import io.github.Samu7173.payment_service.domain.port.out.PaymentEventOutbox;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OutboxEventAdapter implements PaymentEventOutbox {

    static final String AGGREGATE_TYPE = "Payment";

    private final SpringDataOutboxEventRepository outboxEventRepository;
    private final JsonMapper jsonMapper;

    public OutboxEventAdapter(SpringDataOutboxEventRepository outboxEventRepository, JsonMapper jsonMapper) {
        this.outboxEventRepository = outboxEventRepository;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void append(PaymentCreated event) {
        PaymentCreatedMessage message = PaymentCreatedMessage.from(event);
        OutboxEventEntity entity = new OutboxEventEntity(
                event.eventId(),
                AGGREGATE_TYPE,
                event.paymentId(),
                PaymentCreatedMessage.EVENT_TYPE,
                jsonMapper.writeValueAsString(message),
                event.occurredAt()
        );
        outboxEventRepository.save(entity);
    }
}
