package io.github.Samu7173.payment_service.infrastructure.persistence;

import io.github.Samu7173.payment_service.domain.model.Payment;
import io.github.Samu7173.payment_service.domain.model.PaymentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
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
}
