package io.github.Samu7173.payment_service.domain.event;

import io.github.Samu7173.payment_service.domain.model.Payment;
import io.github.Samu7173.payment_service.domain.model.PaymentStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Domain event: a payment order has been created.
 * {@code eventId} is unique per event so that consumers can deduplicate (delivery is at least once).
 */
public record PaymentCreated(
        UUID eventId,
        OffsetDateTime occurredAt,
        UUID paymentId,
        UUID sourceAccountId,
        UUID destinationAccountId,
        BigDecimal amount,
        String currency,
        String description,
        PaymentStatus status
) {

    public static PaymentCreated from(Payment payment) {
        return new PaymentCreated(
                UUID.randomUUID(),
                OffsetDateTime.now(),
                payment.getId(),
                payment.getSourceAccountId(),
                payment.getDestinationAccountId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getDescription(),
                payment.getStatus()
        );
    }
}
