package io.github.Samu7173.payment_service.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PaymentTest {

    @Test
    void paymentWithPositiveAmountAndDifferentAccountsCanBeCreated() {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.50");
        String description = "Test payment";

        Payment payment = new Payment(sourceAccountId, destinationAccountId, amount, description);

        assertNotNull(payment);
        assertEquals(sourceAccountId, payment.getSourceAccountId());
        assertEquals(destinationAccountId, payment.getDestinationAccountId());
        assertEquals(amount, payment.getAmount());
        assertEquals(description, payment.getDescription());
    }

    @Test
    void paymentWithZeroAmountShouldBeRejected() {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal zeroAmount = BigDecimal.ZERO;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Payment(sourceAccountId, destinationAccountId, zeroAmount, "Test")
        );

        assertTrue(exception.getMessage().contains("amount") || exception.getMessage().contains("Amount"));
    }

    @Test
    void paymentWithNegativeAmountShouldBeRejected() {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal negativeAmount = new BigDecimal("-50.00");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Payment(sourceAccountId, destinationAccountId, negativeAmount, "Test")
        );

        assertTrue(exception.getMessage().contains("amount") || exception.getMessage().contains("Amount"));
    }

    @Test
    void paymentWithMoreThanTwoDecimalsShouldBeRejected() {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amountWithThreeDecimals = new BigDecimal("100.123");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Payment(sourceAccountId, destinationAccountId, amountWithThreeDecimals, "Test")
        );

        assertTrue(exception.getMessage().contains("decimal") || exception.getMessage().contains("precision"));
    }

    @Test
    void paymentWithSameSourceAndDestinationAccountShouldBeRejected() {
        UUID sameAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.00");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Payment(sameAccountId, sameAccountId, amount, "Test")
        );

        assertTrue(exception.getMessage().contains("different"));
    }

    @Test
    void validPaymentStartsWithPendingStatus() {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.00");

        Payment payment = new Payment(sourceAccountId, destinationAccountId, amount, "Test");

        assertEquals(PaymentStatus.PENDING, payment.getStatus());
    }

    @Test
    void createdAtAndUpdatedAtRepresentSameInstant() {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.00");

        Payment payment = new Payment(sourceAccountId, destinationAccountId, amount, "Test");

        OffsetDateTime createdAt = payment.getCreatedAt();
        OffsetDateTime updatedAt = payment.getUpdatedAt();

        assertNotNull(createdAt);
        assertNotNull(updatedAt);
        assertEquals(createdAt, updatedAt);
    }
}
