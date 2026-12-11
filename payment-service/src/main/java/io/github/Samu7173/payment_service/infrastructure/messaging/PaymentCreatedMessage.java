package io.github.Samu7173.payment_service.infrastructure.messaging;

import io.github.Samu7173.payment_service.domain.event.PaymentCreated;

import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * JSON contract of the PaymentCreated event published to Kafka (eventVersion 1).
 * {@code amount} is a string with two decimals (e.g. "150.00") so that no consumer loses precision.
 * Documented in docs/specifications/payment-creation.md, section "Events".
 */
public record PaymentCreatedMessage(
        UUID eventId,
        String eventType,
        int eventVersion,
        OffsetDateTime occurredAt,
        UUID paymentId,
        UUID sourceAccountId,
        UUID destinationAccountId,
        String amount,
        String currency,
        String description,
        String status
) {

    public static final String EVENT_TYPE = "PaymentCreated";
    public static final int EVENT_VERSION = 1;

    public static PaymentCreatedMessage from(PaymentCreated event) {
        return new PaymentCreatedMessage(
                event.eventId(),
                EVENT_TYPE,
                EVENT_VERSION,
                event.occurredAt(),
                event.paymentId(),
                event.sourceAccountId(),
                event.destinationAccountId(),
                // The domain guarantees scale <= 2, so this never rounds.
                event.amount().setScale(2, RoundingMode.UNNECESSARY).toPlainString(),
                event.currency(),
                event.description(),
                event.status().name()
        );
    }
}
