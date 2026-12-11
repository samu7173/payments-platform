package io.github.Samu7173.payment_service.domain.port.out;

import io.github.Samu7173.payment_service.domain.event.PaymentCreated;

/**
 * Port for recording payment events in the transactional outbox.
 * The event must be stored in the same transaction as the payment; it is published to Kafka later.
 */
public interface PaymentEventOutbox {

    void append(PaymentCreated event);
}
