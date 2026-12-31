package ecom.apis.service;

import ecom.apis.common.PaymentStatus;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.payment.PaymentGateway;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentEventService {
    private static final Logger logger = LoggerFactory.getLogger(PaymentEventService.class);
    private final JdbcTemplate jdbcTemplate;

    public PaymentEventService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void apply(String provider, PaymentGateway.VerifiedPaymentEvent event) {
        if (event.eventId() == null || event.eventId().isBlank()
            || event.providerPaymentId() == null || event.providerPaymentId().isBlank()
            || event.status() == null || event.amount() == null
            || event.currency() == null || event.currency().length() != 3) {
            throw new IllegalArgumentException("Verified payment event is incomplete");
        }
        int inserted = jdbcTemplate.update(
            """
            INSERT INTO payment_webhook_events (provider, event_id)
            VALUES (?, ?)
            ON CONFLICT (provider, event_id) DO NOTHING
            """,
            provider, event.eventId());
        if (inserted == 0) {
            return;
        }
        Map<String, Object> payment = jdbcTemplate.query(
            """
            SELECT id, order_id, amount, currency, status
            FROM payments
            WHERE provider = ? AND provider_payment_id = ?
            FOR UPDATE
            """,
            rs -> {
                if (!rs.next()) {
                    return null;
                }
                return Map.of(
                    "id", rs.getLong("id"),
                    "order_id", rs.getLong("order_id"),
                    "amount", rs.getBigDecimal("amount"),
                    "currency", rs.getString("currency"),
                    "status", rs.getString("status"));
            },
            provider, event.providerPaymentId());
        if (payment == null) {
            throw new ResourceNotFoundException("Payment not found for provider event");
        }
        if (event.amount() == null
            || ((BigDecimal) payment.get("amount")).compareTo(event.amount()) != 0
            || !payment.get("currency").equals(event.currency())) {
            throw new IllegalArgumentException("Verified provider event amount or currency does not match payment");
        }
        if (!List.of(PaymentStatus.SUCCEEDED, PaymentStatus.FAILED, PaymentStatus.REFUNDED)
            .contains(event.status())) {
            throw new IllegalArgumentException("Provider event has a non-terminal payment status");
        }
        String currentStatus = (String) payment.get("status");
        if ("REFUNDED".equals(currentStatus)
            || ("SUCCEEDED".equals(currentStatus)
                && event.status() != PaymentStatus.REFUNDED)
            || ("FAILED".equals(currentStatus) && event.status() == PaymentStatus.FAILED)) {
            return;
        }
        if (event.status() == PaymentStatus.REFUNDED && !"SUCCEEDED".equals(currentStatus)) {
            throw new IllegalArgumentException("Only a succeeded payment can be refunded");
        }
        jdbcTemplate.update(
            """
            UPDATE payments
            SET status = ?, paid_at = CASE WHEN ? = 'SUCCEEDED' THEN CURRENT_TIMESTAMP ELSE paid_at END
            WHERE id = ?
            """,
            event.status().name(), event.status().name(), payment.get("id"));
        long orderId = ((Number) payment.get("order_id")).longValue();
        if (event.status() == PaymentStatus.SUCCEEDED) {
            int updated = jdbcTemplate.update(
                """
                UPDATE orders SET status = 'PAID', updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND status = 'PENDING_PAYMENT'
                """,
                orderId);
            if (updated == 1) {
                jdbcTemplate.update(
                    """
                    INSERT INTO notifications (user_id, type, title, message, payload)
                    SELECT buyer_id, 'PAYMENT_SUCCEEDED', 'Payment received',
                           'Your order payment was confirmed',
                           jsonb_build_object('orderId', id)
                    FROM orders WHERE id = ?
                    """,
                    orderId);
            } else {
                logger.error("Payment {} succeeded after order {} had already left PENDING_PAYMENT", payment.get("id"), orderId);
            }
        } else if (event.status() == PaymentStatus.REFUNDED) {
            jdbcTemplate.update(
                "UPDATE orders SET status = 'REFUNDED', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND status = 'PAID'",
                orderId);
        }
    }
}
