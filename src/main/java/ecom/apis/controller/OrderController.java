package ecom.apis.controller;

import ecom.apis.DTO.CheckoutRequest;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.security.CurrentUserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {
    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;

    public OrderController(JdbcTemplate jdbcTemplate, CurrentUserService currentUserService) {
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> list(
        Authentication authentication,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        validatePage(page, size);
        long userId = currentUserService.id(authentication);
        List<Map<String, Object>> orders = jdbcTemplate.queryForList(
            """
            SELECT id, order_number, auction_id, buyer_id, seller_id, subtotal, shipping_fee,
                   tax_amount, total_amount, status, created_at, updated_at
            FROM orders
            WHERE buyer_id = ? OR seller_id = ? OR ? = TRUE
            ORDER BY created_at DESC, id DESC
            LIMIT ? OFFSET ?
            """,
            userId, userId, currentUserService.hasRole(authentication, "ADMIN"),
            size, (long) page * size);
        return Map.of("items", orders, "page", page, "size", size);
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(Authentication authentication, @PathVariable long id) {
        long userId = currentUserService.id(authentication);
        List<Map<String, Object>> results = jdbcTemplate.queryForList(
            """
            SELECT id, order_number, auction_id, buyer_id, seller_id, shipping_address_id,
                   shipping_address_snapshot, subtotal, shipping_fee, tax_amount, total_amount,
                   status, created_at, updated_at
            FROM orders
            WHERE id = ? AND (buyer_id = ? OR seller_id = ? OR ? = TRUE)
            """,
            id, userId, userId, currentUserService.hasRole(authentication, "ADMIN"));
        if (results.isEmpty()) {
            throw new ResourceNotFoundException("Order not found");
        }
        return results.getFirst();
    }

    @PostMapping("/{id}/checkout")
    @Transactional
    public Map<String, Object> checkout(
        Authentication authentication,
        @PathVariable long id,
        @Valid @RequestBody CheckoutRequest request
    ) {
        long buyerId = currentUserService.id(authentication);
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
        return get(authentication, id);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
    }
}
