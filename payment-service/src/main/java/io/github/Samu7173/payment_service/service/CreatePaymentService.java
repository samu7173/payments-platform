package io.github.Samu7173.payment_service.service;

import io.github.Samu7173.payment_service.domain.model.Payment;
import io.github.Samu7173.payment_service.domain.event.PaymentCreated;
import io.github.Samu7173.payment_service.domain.port.out.PaymentEventOutbox;
import io.github.Samu7173.payment_service.domain.port.out.PaymentRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

public class CreatePaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentEventOutbox paymentEventOutbox;

    public CreatePaymentService(PaymentRepository paymentRepository, PaymentEventOutbox paymentEventOutbox) {
        this.paymentRepository = paymentRepository;
        this.paymentEventOutbox = paymentEventOutbox;
    }

    /**
     * Saves the payment and records a PaymentCreated event in the outbox atomically:
     * either both are stored or neither is.
     */
    @Transactional
    public Payment createPayment(UUID sourceAccountId, UUID destinationAccountId, BigDecimal amount, String description) {
        Payment payment = new Payment(sourceAccountId, destinationAccountId, amount, description);
        Payment savedPayment = paymentRepository.save(payment);
        paymentEventOutbox.append(PaymentCreated.from(savedPayment));
        return savedPayment;
    }
}
