package ecom.apis.service;

import ecom.apis.common.ResourceNotFoundException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentAttemptService {
    private final JdbcTemplate jdbcTemplate;

    public PaymentAttemptService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Map<String, Object> prepare(long orderId, long buyerId, String provider, UUID idempotencyKey) {
        Map<String, Object> existing = jdbcTemplate.query(
            """
            SELECT p.*, o.order_number
            FROM payments p
            JOIN orders o ON o.id = p.order_id
            WHERE p.idempotency_key = ? AND o.buyer_id = ?
            """,
            rs -> rs.next() ? row(rs) : null,
            idempotencyKey, buyerId);
        if (existing != null) {
            if (((Number) existing.get("order_id")).longValue() != orderId
                || !provider.equals(existing.get("provider"))) {
                throw new IllegalArgumentException("Request ID already used with different parameters");
            }
            return existing;
        }

        Map<String, Object> order = jdbcTemplate.query(
            """
            SELECT id, order_number, total_amount, status, shipping_address_snapshot
            FROM orders WHERE id = ? AND buyer_id = ? FOR UPDATE
            """,
            rs -> {
                if (!rs.next()) {
                    return null;
                }
                Map<String, Object> values = new HashMap<>();
                values.put("id", rs.getLong("id"));
                values.put("orderNumber", rs.getString("order_number"));
                values.put("amount", rs.getBigDecimal("total_amount"));
                values.put("status", rs.getString("status"));
                values.put("hasShippingAddress", rs.getObject("shipping_address_snapshot") != null);
                return values;
            },
            orderId, buyerId);
        if (order == null) {
            throw new ResourceNotFoundException("Pending order not found");
        }
        if (!"PENDING_PAYMENT".equals(order.get("status")) || !Boolean.TRUE.equals(order.get("hasShippingAddress"))) {
            throw new IllegalArgumentException("Complete checkout and select a shipping address before payment");
        }

        Long paymentId = jdbcTemplate.queryForObject(
            """
            INSERT INTO payments (order_id, provider, amount, currency, status, idempotency_key)
            VALUES (?, ?, ?, 'INR', 'INITIATED', ?)
            RETURNING id
            """,
            Long.class,
            orderId, provider, order.get("amount"), idempotencyKey);
        Map<String, Object> attempt = new HashMap<>();
        attempt.put("id", paymentId);
        attempt.put("order_id", orderId);
        attempt.put("order_number", order.get("orderNumber"));
        attempt.put("provider", provider);
        attempt.put("amount", order.get("amount"));
        attempt.put("currency", "INR");
        attempt.put("status", "INITIATED");
        attempt.put("provider_payment_id", null);
        return attempt;
    }

    private Map<String, Object> row(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> result = new HashMap<>();
        result.put("id", rs.getLong("id"));
        result.put("order_id", rs.getLong("order_id"));
        result.put("provider", rs.getString("provider"));
        result.put("provider_payment_id", rs.getString("provider_payment_id"));
        result.put("amount", rs.getBigDecimal("amount"));
        result.put("currency", rs.getString("currency"));
        result.put("status", rs.getString("status"));
        result.put("checkout_url", rs.getString("checkout_url"));
        result.put("order_number", rs.getString("order_number"));
        return result;
    }
}
