package ecom.apis.payment;

import ecom.apis.common.PaymentStatus;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpHeaders;

public interface PaymentGateway {
    String providerCode();

    GatewayPayment startPayment(
        String orderNumber,
        BigDecimal amount,
        String currency,
        UUID idempotencyKey
    );

    Optional<VerifiedPaymentEvent> verifyWebhook(HttpHeaders headers, String body);

    record GatewayPayment(String providerPaymentId, String checkoutUrl) {}

    record VerifiedPaymentEvent(
        String eventId,
        String providerPaymentId,
        PaymentStatus status,
        BigDecimal amount,
        String currency
    ) {}
}
