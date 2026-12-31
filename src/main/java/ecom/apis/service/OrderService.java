package ecom.apis.service;

import ecom.apis.DTO.CheckoutRequest;
import ecom.apis.common.ResourceNotFoundException;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    private final JdbcTemplate jdbcTemplate;

    public OrderService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Object> list(long userId, boolean isAdmin, int page, int size) {
        validatePage(page, size);
        List<Map<String, Object>> orders = jdbcTemplate.queryForList(
            """
            SELECT id, order_number, auction_id, buyer_id, seller_id, subtotal, shipping_fee,
                   tax_amount, total_amount, status, created_at, updated_at
            FROM orders
            WHERE buyer_id = ? OR seller_id = ? OR ? = TRUE
            ORDER BY created_at DESC, id DESC
            LIMIT ? OFFSET ?
            """,
            userId, userId, isAdmin, size, (long) page * size);
        return Map.of("items", orders, "page", page, "size", size);
    }

    public Map<String, Object> get(long id, long userId, boolean isAdmin) {
        List<Map<String, Object>> results = jdbcTemplate.queryForList(
            """
            SELECT id, order_number, auction_id, buyer_id, seller_id, shipping_address_id,
                   shipping_address_snapshot, subtotal, shipping_fee, tax_amount, total_amount,
                   status, created_at, updated_at
            FROM orders
            WHERE id = ? AND (buyer_id = ? OR seller_id = ? OR ? = TRUE)
            """,
            id, userId, userId, isAdmin);
        if (results.isEmpty()) {
            throw new ResourceNotFoundException("Order not found");
        }
        return results.getFirst();
    }

    @Transactional
    public Map<String, Object> checkout(long id, long buyerId, boolean isAdmin, CheckoutRequest request) {
        Map<String, Object> order = jdbcTemplate.query(
            """
            SELECT id, status FROM orders WHERE id = ? AND buyer_id = ? FOR UPDATE
            """,
            rs -> rs.next() ? Map.of("id", rs.getLong("id"), "status", rs.getString("status")) : null,
            id, buyerId);
        if (order == null || !"PENDING_PAYMENT".equals(order.get("status"))) {
            throw new ResourceNotFoundException("Pending order not found");
        }
        Boolean addressOwned = jdbcTemplate.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM user_addresses WHERE id = ? AND user_id = ?)",
            Boolean.class,
            request.shippingAddressId(), buyerId);
        if (!Boolean.TRUE.equals(addressOwned)) {
            throw new IllegalArgumentException("Shipping address must belong to the buyer");
        }
        int updated = jdbcTemplate.update(
            """
            UPDATE orders
            SET shipping_address_id = ?,
                shipping_address_snapshot = (
                    SELECT jsonb_build_object(
                        'recipientName', recipient_name,
                        'phone', phone,
                        'addressLine1', address_line1,
                        'addressLine2', address_line2,
                        'city', city,
                        'state', state,
                        'postalCode', postal_code,
                        'countryCode', country_code
                    )
                    FROM user_addresses WHERE id = ? AND user_id = ?
                ),
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ? AND buyer_id = ? AND status = 'PENDING_PAYMENT'
            """,
            request.shippingAddressId(), request.shippingAddressId(), buyerId, id, buyerId);
        if (updated != 1) {
            throw new ResourceNotFoundException("Pending order not found");
        }
        return get(id, buyerId, isAdmin);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
    }
}
