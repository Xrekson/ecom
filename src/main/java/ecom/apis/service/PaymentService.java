package ecom.apis.service;

import ecom.apis.common.PaymentProviderException;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.payment.PaymentGateway;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class PaymentService {
    private final JdbcTemplate jdbcTemplate;
    private final List<PaymentGateway> gateways;
    private final PaymentAttemptService paymentAttemptService;
    private final PaymentEventService paymentEventService;

    public PaymentService(
        JdbcTemplate jdbcTemplate,
        List<PaymentGateway> gateways,
        PaymentAttemptService paymentAttemptService,
        PaymentEventService paymentEventService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.gateways = gateways;
        this.paymentAttemptService = paymentAttemptService;
        this.paymentEventService = paymentEventService;
    }

    public Map<String, Object> startPayment(
        long orderId,
        long buyerId,
        String provider,
        UUID idempotencyKey
    ) {
        PaymentGateway gateway = gateway(provider);
        String providerCode = gateway.providerCode();
        Map<String, Object> attempt = paymentAttemptService.prepare(
            orderId, buyerId, providerCode, idempotencyKey);
        if (attempt.get("provider_payment_id") != null) {
            return attempt;
        }

        PaymentGateway.GatewayPayment response;
        try {
            response = gateway.startPayment(
                (String) attempt.get("order_number"),
                (BigDecimal) attempt.get("amount"),
                (String) attempt.get("currency"),
                idempotencyKey);
            if (response == null || response.providerPaymentId() == null || response.providerPaymentId().isBlank()
                || response.checkoutUrl() == null || response.checkoutUrl().isBlank()) {
                throw new IllegalStateException("Payment provider returned an incomplete payment session");
            }
        } catch (RuntimeException exception) {
            failAttempt(((Number) attempt.get("id")).longValue());
            throw new PaymentProviderException("Payment provider could not start the payment", exception);
        }

        jdbcTemplate.update(
            """
            UPDATE payments
            SET provider_payment_id = ?, checkout_url = ?, status = 'PENDING'
            WHERE id = ? AND provider_payment_id IS NULL
            """,
            response.providerPaymentId(), response.checkoutUrl(), attempt.get("id"));
        return jdbcTemplate.queryForMap("SELECT * FROM payments WHERE id = ?", attempt.get("id"));
    }

    public List<Map<String, Object>> listPayments(long orderId, long userId, boolean isAdmin) {
        Boolean canView = jdbcTemplate.queryForObject(
            """
            SELECT EXISTS (
                SELECT 1 FROM orders
                WHERE id = ? AND (buyer_id = ? OR seller_id = ? OR ? = TRUE)
            )
            """,
            Boolean.class,
            orderId, userId, userId, isAdmin);
        if (!Boolean.TRUE.equals(canView)) {
            throw new ResourceNotFoundException("Order not found");
        }
        return jdbcTemplate.queryForList(
            """
            SELECT id, order_id, provider, provider_payment_id, amount, currency, status,
                   paid_at, created_at, checkout_url
            FROM payments WHERE order_id = ?
            ORDER BY created_at DESC
            """,
            orderId);
    }

    public void processWebhook(String provider, HttpHeaders headers, String body) {
        PaymentGateway gateway = gateway(provider);
        PaymentGateway.VerifiedPaymentEvent event = gateway.verifyWebhook(headers, body)
            .orElse(null);
        if (event == null) {
            return;
        }
        paymentEventService.apply(gateway.providerCode(), event);
    }

    private PaymentGateway gateway(String provider) {
        return gateways.stream()
            .filter(candidate -> candidate.providerCode().equalsIgnoreCase(provider))
            .findFirst()
            .orElseThrow(() -> new PaymentProviderException(
                "No payment provider adapter is configured for " + provider));
    }

    private void failAttempt(long id) {
        jdbcTemplate.update("UPDATE payments SET status = 'FAILED' WHERE id = ? AND status = 'INITIATED'", id);
    }

}
