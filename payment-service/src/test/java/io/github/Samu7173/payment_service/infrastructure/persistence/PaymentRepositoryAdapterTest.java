package io.github.Samu7173.payment_service.infrastructure.persistence;

import io.github.Samu7173.payment_service.domain.model.Payment;
import io.github.Samu7173.payment_service.domain.model.PaymentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import(PaymentRepositoryAdapter.class)
class PaymentRepositoryAdapterTest {

    @Autowired
    private PaymentRepositoryAdapter paymentRepositoryAdapter;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void saveAndFindByIdPersistsAndRetrievesPaymentCorrectly() {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.50");
        String description = "Integration test";

        Payment payment = new Payment(sourceAccountId, destinationAccountId, amount, description);
        Payment savedPayment = paymentRepositoryAdapter.save(payment);

        assertNotNull(savedPayment);
        assertNotNull(savedPayment.getId());
        assertEquals(sourceAccountId, savedPayment.getSourceAccountId());
        assertEquals(destinationAccountId, savedPayment.getDestinationAccountId());
        assertEquals(amount, savedPayment.getAmount());
        assertEquals("EUR", savedPayment.getCurrency());
        assertEquals(description, savedPayment.getDescription());
        assertEquals(PaymentStatus.PENDING, savedPayment.getStatus());
        assertNotNull(savedPayment.getCreatedAt());
        assertNotNull(savedPayment.getUpdatedAt());
        assertEquals(savedPayment.getCreatedAt(), savedPayment.getUpdatedAt());

        entityManager.flush();
        entityManager.clear();

        UUID paymentId = savedPayment.getId();
        Payment retrievedPayment = paymentRepositoryAdapter.findById(paymentId).orElse(null);

        assertNotNull(retrievedPayment);
        assertEquals(paymentId, retrievedPayment.getId());
        assertEquals(sourceAccountId, retrievedPayment.getSourceAccountId());
        assertEquals(destinationAccountId, retrievedPayment.getDestinationAccountId());
        assertEquals(amount, retrievedPayment.getAmount());
        assertEquals("EUR", retrievedPayment.getCurrency());
        assertEquals(description, retrievedPayment.getDescription());
        assertEquals(PaymentStatus.PENDING, retrievedPayment.getStatus());
        assertNotNull(retrievedPayment.getCreatedAt());
        assertNotNull(retrievedPayment.getUpdatedAt());
        assertEquals(retrievedPayment.getCreatedAt(), retrievedPayment.getUpdatedAt());
    }

    @Test
    void findByIdRestoresStoredIdTimestampsAndStatusWithoutGeneratingNewValues() {
        UUID id = UUID.randomUUID();
        // Microsecond precision: the column is timestamp(6).
        OffsetDateTime createdAt = OffsetDateTime.of(2024, 1, 15, 10, 30, 0, 123_456_000, ZoneOffset.UTC);
        OffsetDateTime updatedAt = OffsetDateTime.of(2024, 1, 16, 8, 0, 0, 654_321_000, ZoneOffset.UTC);

        PaymentEntity entity = new PaymentEntity();
        entity.setId(id);
        entity.setSourceAccountId(UUID.randomUUID());
        entity.setDestinationAccountId(UUID.randomUUID());
        entity.setAmount(new BigDecimal("75.25"));
        entity.setCurrency("EUR");
        entity.setDescription("Stored payment");
        entity.setStatus(PaymentStatus.PROCESSING);
        entity.setCreatedAt(createdAt);
        entity.setUpdatedAt(updatedAt);
        entityManager.persistAndFlush(entity);
        entityManager.clear();

        Payment restored = paymentRepositoryAdapter.findById(id).orElseThrow();

        assertEquals(id, restored.getId());
        // isEqual compares the instant: the database may return a different offset.
        assertTrue(createdAt.isEqual(restored.getCreatedAt()),
                () -> "createdAt expected " + createdAt + " but was " + restored.getCreatedAt());
        assertTrue(updatedAt.isEqual(restored.getUpdatedAt()),
                () -> "updatedAt expected " + updatedAt + " but was " + restored.getUpdatedAt());
        assertEquals(PaymentStatus.PROCESSING, restored.getStatus());
    }
}
