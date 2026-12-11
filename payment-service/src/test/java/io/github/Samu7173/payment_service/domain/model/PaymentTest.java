package io.github.Samu7173.payment_service.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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

    // --- restore ---

    private static final UUID STORED_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SOURCE = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID DESTINATION = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final OffsetDateTime STORED_CREATED_AT = OffsetDateTime.of(2024, 1, 15, 10, 30, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime STORED_UPDATED_AT = OffsetDateTime.of(2024, 1, 16, 8, 0, 0, 0, ZoneOffset.UTC);

    private static Payment restoreWith(UUID id, BigDecimal amount, PaymentStatus status,
                                       OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        return Payment.restore(id, SOURCE, DESTINATION, amount, "EUR", "Stored payment", status, createdAt, updatedAt);
    }

    @Test
    void restoreKeepsIdCreatedAtAndUpdatedAt() {
        Payment payment = restoreWith(STORED_ID, new BigDecimal("50.00"), PaymentStatus.PENDING,
                STORED_CREATED_AT, STORED_UPDATED_AT);

        assertEquals(STORED_ID, payment.getId());
        assertEquals(STORED_CREATED_AT, payment.getCreatedAt());
        assertEquals(STORED_UPDATED_AT, payment.getUpdatedAt());
    }

    @Test
    void restoreKeepsAllOtherFieldsIncludingNonPendingStatus() {
        Payment payment = restoreWith(STORED_ID, new BigDecimal("50.00"), PaymentStatus.COMPLETED,
                STORED_CREATED_AT, STORED_UPDATED_AT);

        assertEquals(SOURCE, payment.getSourceAccountId());
        assertEquals(DESTINATION, payment.getDestinationAccountId());
        assertEquals(new BigDecimal("50.00"), payment.getAmount());
        assertEquals("EUR", payment.getCurrency());
        assertEquals("Stored payment", payment.getDescription());
        assertEquals(PaymentStatus.COMPLETED, payment.getStatus());
    }

    @Test
    void restoreRejectsNullId() {
        assertThrows(IllegalArgumentException.class, () -> restoreWith(null, new BigDecimal("50.00"),
                PaymentStatus.PENDING, STORED_CREATED_AT, STORED_UPDATED_AT));
    }

    @Test
    void restoreRejectsNullStatus() {
        assertThrows(IllegalArgumentException.class, () -> restoreWith(STORED_ID, new BigDecimal("50.00"),
                null, STORED_CREATED_AT, STORED_UPDATED_AT));
    }

    @Test
    void restoreRejectsNullCreatedAt() {
        assertThrows(IllegalArgumentException.class, () -> restoreWith(STORED_ID, new BigDecimal("50.00"),
                PaymentStatus.PENDING, null, STORED_UPDATED_AT));
    }

    @Test
    void restoreRejectsNullUpdatedAt() {
        assertThrows(IllegalArgumentException.class, () -> restoreWith(STORED_ID, new BigDecimal("50.00"),
                PaymentStatus.PENDING, STORED_CREATED_AT, null));
    }

    @Test
    void restoreAppliesCreationInvariants() {
        assertThrows(IllegalArgumentException.class, () -> restoreWith(STORED_ID, BigDecimal.ZERO,
                PaymentStatus.PENDING, STORED_CREATED_AT, STORED_UPDATED_AT));
    }
}
