package io.github.Samu7173.payment_service.web;

import io.github.Samu7173.payment_service.domain.model.Payment;
import io.github.Samu7173.payment_service.generated.api.PaymentsApi;
import io.github.Samu7173.payment_service.generated.model.CreatePaymentRequest;
import io.github.Samu7173.payment_service.generated.model.PaymentResponse;
import io.github.Samu7173.payment_service.mapper.PaymentApiMapper;
import io.github.Samu7173.payment_service.service.CreatePaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PaymentsController implements PaymentsApi {

    private final CreatePaymentService createPaymentService;
    private final PaymentApiMapper paymentApiMapper;

    public PaymentsController(CreatePaymentService createPaymentService, PaymentApiMapper paymentApiMapper) {
        this.createPaymentService = createPaymentService;
        this.paymentApiMapper = paymentApiMapper;
    }

    @Override
    public ResponseEntity<PaymentResponse> createPayment(CreatePaymentRequest createPaymentRequest) {
        Payment payment = createPaymentService.createPayment(
                createPaymentRequest.getSourceAccountId(),
                createPaymentRequest.getDestinationAccountId(),
                createPaymentRequest.getAmount(),
                createPaymentRequest.getDescription()
        );

        PaymentResponse response = paymentApiMapper.toPaymentResponse(payment);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
