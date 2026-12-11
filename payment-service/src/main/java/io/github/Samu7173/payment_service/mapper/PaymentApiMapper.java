package io.github.Samu7173.payment_service.mapper;

import io.github.Samu7173.payment_service.domain.model.Payment;
import io.github.Samu7173.payment_service.domain.model.PaymentStatus;
import io.github.Samu7173.payment_service.generated.model.CreatePaymentRequest;
import io.github.Samu7173.payment_service.generated.model.PaymentResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface PaymentApiMapper {

    @Mapping(target = "currency", expression = "java(mapCurrency(payment.getCurrency()))")
    @Mapping(target = "status", expression = "java(mapStatus(payment.getStatus()))")
    PaymentResponse toPaymentResponse(Payment payment);

    default io.github.Samu7173.payment_service.generated.model.PaymentResponse.CurrencyEnum mapCurrency(String currency) {
        return io.github.Samu7173.payment_service.generated.model.PaymentResponse.CurrencyEnum.fromValue(currency);
    }

    default io.github.Samu7173.payment_service.generated.model.PaymentStatus mapStatus(PaymentStatus status) {
        return io.github.Samu7173.payment_service.generated.model.PaymentStatus.valueOf(status.name());
    }
}
