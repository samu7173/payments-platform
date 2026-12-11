package io.github.Samu7173.payment_service.service;

import io.github.Samu7173.payment_service.domain.model.Payment;
import io.github.Samu7173.payment_service.domain.model.PaymentStatus;
import io.github.Samu7173.payment_service.domain.event.PaymentCreated;
import io.github.Samu7173.payment_service.domain.port.out.PaymentEventOutbox;
import io.github.Samu7173.payment_service.domain.port.out.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreatePaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentEventOutbox paymentEventOutbox;

    @Test
    void createPaymentAppendsPaymentCreatedEventForSavedPaymentAfterSaving() {
        CreatePaymentService service = new CreatePaymentService(paymentRepository, paymentEventOutbox);
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.50");
        Payment savedPayment = new Payment(sourceAccountId, destinationAccountId, amount, "Rent");

        when(paymentRepository.save(any(Payment.class))).thenReturn(savedPayment);

        service.createPayment(sourceAccountId, destinationAccountId, amount, "Rent");

        InOrder inOrder = inOrder(paymentRepository, paymentEventOutbox);
        inOrder.verify(paymentRepository).save(any(Payment.class));
        ArgumentCaptor<PaymentCreated> captor = ArgumentCaptor.forClass(PaymentCreated.class);
        inOrder.verify(paymentEventOutbox).append(captor.capture());

        PaymentCreated event = captor.getValue();
        assertNotNull(event.eventId());
        assertNotNull(event.occurredAt());
        assertEquals(savedPayment.getId(), event.paymentId());
        assertEquals(sourceAccountId, event.sourceAccountId());
        assertEquals(destinationAccountId, event.destinationAccountId());
        assertEquals(amount, event.amount());
        assertEquals("EUR", event.currency());
        assertEquals("Rent", event.description());
        assertEquals(PaymentStatus.PENDING, event.status());
    }

    @Test
    void createPaymentWithInvalidDataAppendsNoEvent() {
        CreatePaymentService service = new CreatePaymentService(paymentRepository, paymentEventOutbox);
        UUID sameAccountId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class,
                () -> service.createPayment(sameAccountId, sameAccountId, new BigDecimal("10.00"), null));

        verifyNoInteractions(paymentRepository, paymentEventOutbox);
    }

    @Test
    void createPaymentAppendsNoEventWhenSaveFails() {
        CreatePaymentService service = new CreatePaymentService(paymentRepository, paymentEventOutbox);
        when(paymentRepository.save(any(Payment.class))).thenThrow(new RuntimeException("Database error"));

        assertThrows(RuntimeException.class, () -> service.createPayment(
                UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("10.00"), null));

        verifyNoInteractions(paymentEventOutbox);
    }

    @Test
    void createPaymentWithValidDataCallsRepositorySaveExactlyOnce() {
        CreatePaymentService service = new CreatePaymentService(paymentRepository, paymentEventOutbox);
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.50");
        String description = "Test payment";
        Payment savedPayment = new Payment(sourceAccountId, destinationAccountId, amount, description);

        when(paymentRepository.save(any(Payment.class))).thenReturn(savedPayment);

        service.createPayment(sourceAccountId, destinationAccountId, amount, description);

        verify(paymentRepository, times(1)).save(any(Payment.class));
    }

    @Test
    void createPaymentSendsCorrectDataToRepositorySave() {
        CreatePaymentService service = new CreatePaymentService(paymentRepository, paymentEventOutbox);
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.50");
        String description = "Test payment";
        Payment savedPayment = new Payment(sourceAccountId, destinationAccountId, amount, description);

        when(paymentRepository.save(any(Payment.class))).thenReturn(savedPayment);

        service.createPayment(sourceAccountId, destinationAccountId, amount, description);

        verify(paymentRepository).save(argThat(payment ->
                payment.getSourceAccountId().equals(sourceAccountId) &&
                payment.getDestinationAccountId().equals(destinationAccountId) &&
                payment.getAmount().equals(amount) &&
                payment.getDescription().equals(description)
        ));
    }

    @Test
    void createPaymentReturnsExactlyWhatRepositorySaveReturns() {
        CreatePaymentService service = new CreatePaymentService(paymentRepository, paymentEventOutbox);
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.50");
        String description = "Test payment";
        Payment savedPayment = new Payment(sourceAccountId, destinationAccountId, amount, description);

        when(paymentRepository.save(any(Payment.class))).thenReturn(savedPayment);

        Payment result = service.createPayment(sourceAccountId, destinationAccountId, amount, description);

        assertSame(savedPayment, result);
    }

    @Test
    void createPaymentPropagatesExceptionFromRepositorySave() {
        CreatePaymentService service = new CreatePaymentService(paymentRepository, paymentEventOutbox);
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.50");
        String description = "Test payment";
        RuntimeException expectedException = new RuntimeException("Database error");

        when(paymentRepository.save(any(Payment.class))).thenThrow(expectedException);

        RuntimeException thrownException = assertThrows(
                RuntimeException.class,
                () -> service.createPayment(sourceAccountId, destinationAccountId, amount, description)
        );

        assertSame(expectedException, thrownException);
        assertEquals("Database error", thrownException.getMessage());
    }
}
