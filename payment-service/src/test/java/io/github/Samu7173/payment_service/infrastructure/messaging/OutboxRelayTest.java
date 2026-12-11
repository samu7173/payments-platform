package io.github.Samu7173.payment_service.infrastructure.messaging;

import io.github.Samu7173.payment_service.infrastructure.persistence.OutboxEventEntity;
import io.github.Samu7173.payment_service.infrastructure.persistence.SpringDataOutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    private static final String TOPIC = "payments.payment-created.v1";

    @Mock
    private SpringDataOutboxEventRepository outboxEventRepository;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private OutboxRelay relay;

    @BeforeEach
    void setUp() {
        relay = new OutboxRelay(outboxEventRepository, kafkaTemplate, TOPIC, 100, Duration.ofSeconds(1));
    }

    @Test
    void publishesPendingEventsKeyedByPaymentIdAndMarksThemPublished() {
        OutboxEventEntity first = pendingEvent("{\"n\":1}");
        OutboxEventEntity second = pendingEvent("{\"n\":2}");
        when(outboxEventRepository.findByPublishedAtIsNullOrderByOccurredAtAsc(Limit.of(100)))
                .thenReturn(List.of(first, second));
        when(kafkaTemplate.send(eq(TOPIC), any(String.class), any(String.class))).thenReturn(sent());

        relay.publishPending();

        verify(kafkaTemplate).send(TOPIC, first.getAggregateId().toString(), "{\"n\":1}");
        verify(kafkaTemplate).send(TOPIC, second.getAggregateId().toString(), "{\"n\":2}");
        assertNotNull(first.getPublishedAt());
        assertNotNull(second.getPublishedAt());
        verify(outboxEventRepository).save(first);
        verify(outboxEventRepository).save(second);
    }

    @Test
    void stopsAtFirstFailureWithoutMarkingAndKeepsOrder() {
        OutboxEventEntity first = pendingEvent("{\"n\":1}");
        OutboxEventEntity second = pendingEvent("{\"n\":2}");
        when(outboxEventRepository.findByPublishedAtIsNullOrderByOccurredAtAsc(Limit.of(100)))
                .thenReturn(List.of(first, second));
        when(kafkaTemplate.send(TOPIC, first.getAggregateId().toString(), "{\"n\":1}"))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        relay.publishPending();

        assertNull(first.getPublishedAt());
        assertNull(second.getPublishedAt());
        verify(kafkaTemplate, never()).send(TOPIC, second.getAggregateId().toString(), "{\"n\":2}");
        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void doesNothingWhenThereAreNoPendingEvents() {
        when(outboxEventRepository.findByPublishedAtIsNullOrderByOccurredAtAsc(Limit.of(100))).thenReturn(List.of());

        relay.publishPending();

        verifyNoInteractions(kafkaTemplate);
    }

    private static OutboxEventEntity pendingEvent(String payload) {
        return new OutboxEventEntity(UUID.randomUUID(), "Payment", UUID.randomUUID(), "PaymentCreated",
                payload, OffsetDateTime.now());
    }

    @SuppressWarnings("unchecked")
    private static CompletableFuture<SendResult<String, String>> sent() {
        return CompletableFuture.completedFuture(mock(SendResult.class));
    }
}
