package io.github.Samu7173.payment_service.infrastructure.persistence;

import io.github.Samu7173.payment_service.domain.model.Payment;
import io.github.Samu7173.payment_service.domain.event.PaymentCreated;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Limit;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class OutboxEventAdapterTest {

    @Autowired
    private SpringDataOutboxEventRepository outboxEventRepository;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private OutboxEventAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new OutboxEventAdapter(outboxEventRepository, jsonMapper);
    }

    @Test
    void appendStoresUnpublishedRowWithPaymentCreatedJsonPayload() {
        Payment payment = new Payment(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("150"), "Rent");
        PaymentCreated event = PaymentCreated.from(payment);

        adapter.append(event);

        List<OutboxEventEntity> pending = outboxEventRepository.findByPublishedAtIsNullOrderByOccurredAtAsc(Limit.of(10));
        assertEquals(1, pending.size());
        OutboxEventEntity row = pending.getFirst();
        assertEquals(event.eventId(), row.getId());
        assertEquals("Payment", row.getAggregateType());
        assertEquals(payment.getId(), row.getAggregateId());
        assertEquals("PaymentCreated", row.getEventType());
        assertNotNull(row.getOccurredAt());
        assertNull(row.getPublishedAt());

        JsonNode json = jsonMapper.readTree(row.getPayload());
        assertEquals(event.eventId().toString(), json.get("eventId").asString());
        assertEquals("PaymentCreated", json.get("eventType").asString());
        assertEquals(1, json.get("eventVersion").asInt());
        assertTrue(json.get("occurredAt").isString());
        assertEquals(payment.getId().toString(), json.get("paymentId").asString());
        assertEquals(payment.getSourceAccountId().toString(), json.get("sourceAccountId").asString());
        assertEquals(payment.getDestinationAccountId().toString(), json.get("destinationAccountId").asString());
        assertTrue(json.get("amount").isString(), "amount must be a JSON string");
        assertEquals("150.00", json.get("amount").asString());
        assertEquals("EUR", json.get("currency").asString());
        assertEquals("Rent", json.get("description").asString());
        assertEquals("PENDING", json.get("status").asString());
    }

    @Test
    void pendingQueryReturnsOnlyUnpublishedRowsOldestFirst() {
        OffsetDateTime base = OffsetDateTime.now();
        OutboxEventEntity newer = row(base.plusSeconds(2));
        OutboxEventEntity older = row(base.plusSeconds(1));
        OutboxEventEntity alreadyPublished = row(base);
        alreadyPublished.setPublishedAt(base.plusSeconds(3));
        outboxEventRepository.saveAll(List.of(newer, older, alreadyPublished));

        List<OutboxEventEntity> pending = outboxEventRepository.findByPublishedAtIsNullOrderByOccurredAtAsc(Limit.of(10));

        assertEquals(List.of(older.getId(), newer.getId()),
                pending.stream().map(OutboxEventEntity::getId).toList());
    }

    private static OutboxEventEntity row(OffsetDateTime occurredAt) {
        return new OutboxEventEntity(UUID.randomUUID(), "Payment", UUID.randomUUID(), "PaymentCreated", "{}", occurredAt);
    }
}
