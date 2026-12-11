package io.github.Samu7173.payment_service.infrastructure.messaging;

import io.github.Samu7173.payment_service.infrastructure.persistence.OutboxEventEntity;
import io.github.Samu7173.payment_service.infrastructure.persistence.SpringDataOutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Publishes pending outbox events to Kafka, oldest first, keyed by payment id.
 * <p>
 * Delivery is at least once: if the send succeeds but marking the row fails, the event is sent again.
 * The relay stops at the first failure so that events keep their order, and retries on the next run.
 * Designed for a single instance; several instances would need row locking (SELECT ... FOR UPDATE SKIP LOCKED).
 */
@Component
@ConditionalOnProperty(name = "payments.outbox.relay.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final SpringDataOutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;
    private final int batchSize;
    private final Duration sendTimeout;

    public OutboxRelay(SpringDataOutboxEventRepository outboxEventRepository,
                       KafkaTemplate<String, String> kafkaTemplate,
                       @Value("${payments.kafka.topics.payment-created}") String topic,
                       @Value("${payments.outbox.relay.batch-size:100}") int batchSize,
                       @Value("${payments.outbox.relay.send-timeout:5s}") Duration sendTimeout) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
        this.batchSize = batchSize;
        this.sendTimeout = sendTimeout;
    }

    @Scheduled(fixedDelayString = "${payments.outbox.relay.fixed-delay:1000}")
    public void publishPending() {
        List<OutboxEventEntity> pending =
                outboxEventRepository.findByPublishedAtIsNullOrderByOccurredAtAsc(Limit.of(batchSize));

        for (OutboxEventEntity event : pending) {
            try {
                kafkaTemplate.send(topic, event.getAggregateId().toString(), event.getPayload())
                        .get(sendTimeout.toMillis(), TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (ExecutionException | TimeoutException | RuntimeException e) {
                log.warn("Could not publish outbox event {} ({}); will retry on the next run: {}",
                        event.getId(), event.getEventType(), e.getMessage());
                return;
            }
            event.setPublishedAt(OffsetDateTime.now());
            outboxEventRepository.save(event);
            log.debug("Published outbox event {} to {}", event.getId(), topic);
        }
    }
}
