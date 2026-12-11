package io.github.Samu7173.payment_service.config;

import io.github.Samu7173.payment_service.domain.port.out.PaymentEventOutbox;
import io.github.Samu7173.payment_service.domain.port.out.PaymentRepository;
import io.github.Samu7173.payment_service.service.CreatePaymentService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentServiceConfiguration {

    @Bean
    public CreatePaymentService createPaymentService(PaymentRepository paymentRepository,
                                                     PaymentEventOutbox paymentEventOutbox) {
        return new CreatePaymentService(paymentRepository, paymentEventOutbox);
    }
}
