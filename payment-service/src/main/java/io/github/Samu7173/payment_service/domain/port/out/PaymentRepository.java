package io.github.Samu7173.payment_service.domain.port.out;

import io.github.Samu7173.payment_service.domain.model.Payment;

import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository {

    Payment save(Payment payment);

    Optional<Payment> findById(UUID id);
}
