package ecom.apis.controller;

import ecom.apis.DTO.ShipmentUpdateRequest;
import ecom.apis.common.OrderStatus;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.common.ShipmentStatus;
import ecom.apis.security.CurrentUserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders/{orderId}/shipment")
public class ShipmentController {
    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;

    public ShipmentController(JdbcTemplate jdbcTemplate, CurrentUserService currentUserService) {
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> get(Authentication authentication, @PathVariable long orderId) {
        long userId = currentUserService.id(authentication);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
            """
            SELECT s.* FROM shipments s
            JOIN orders o ON o.id = s.order_id
            WHERE s.order_id = ?
              AND (o.buyer_id = ? OR o.seller_id = ? OR ? = TRUE)
            """,
            orderId, userId, userId, currentUserService.hasRole(authentication, "ADMIN"));
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Shipment not found");
        }
        return rows.getFirst();
    }

    @PatchMapping
    @Transactional
    public Map<String, Object> update(
        Authentication authentication,
        @PathVariable long orderId,
        @Valid @RequestBody ShipmentUpdateRequest request
    ) {
        currentUserService.requireRole(authentication, "SELLER");
        long sellerId = currentUserService.id(authentication);
        Map<String, Object> order = jdbcTemplate.query(
            """
            SELECT id, buyer_id, status FROM orders WHERE id = ? AND seller_id = ? FOR UPDATE
            """,
            rs -> rs.next() ? Map.of(
                "id", rs.getLong("id"),
                "buyerId", rs.getLong("buyer_id"),
                "status", rs.getString("status")) : null,
            orderId, sellerId);
        if (order == null) {
            throw new ResourceNotFoundException("Order not found for this seller");
        }
        if (!OrderStatus.PAID.name().equals(order.get("status"))
            && !OrderStatus.PROCESSING.name().equals(order.get("status"))
            && !OrderStatus.SHIPPED.name().equals(order.get("status"))) {
            throw new IllegalArgumentException("Order is not eligible for fulfillment");
        }
        if (request.status() == null) {
            throw new IllegalArgumentException("Shipment status is required");
        }

        ShipmentStatus previous = jdbcTemplate.query(
            "SELECT status FROM shipments WHERE order_id = ?",
            rs -> rs.next() ? ShipmentStatus.valueOf(rs.getString(1)) : null,
            orderId);
        validateTransition(previous, request.status());
        if (previous == null && request.status() != ShipmentStatus.PENDING) {
            throw new IllegalArgumentException("Shipment must be created in PENDING state");
        }

        jdbcTemplate.update(
            """
            INSERT INTO shipments (order_id, carrier, tracking_number, status, shipped_at, delivered_at)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (order_id) DO UPDATE SET
                carrier = COALESCE(EXCLUDED.carrier, shipments.carrier),
                tracking_number = COALESCE(EXCLUDED.tracking_number, shipments.tracking_number),
                status = EXCLUDED.status,
                shipped_at = COALESCE(shipments.shipped_at, EXCLUDED.shipped_at),
                delivered_at = COALESCE(shipments.delivered_at, EXCLUDED.delivered_at),
                updated_at = CURRENT_TIMESTAMP
            """,
            orderId, request.carrier(), request.trackingNumber(), request.status().name(),
            request.status() == ShipmentStatus.SHIPPED ? java.time.OffsetDateTime.now() : null,
            request.status() == ShipmentStatus.DELIVERED ? java.time.OffsetDateTime.now() : null);

        OrderStatus orderStatus = switch (request.status()) {
            case PENDING -> OrderStatus.PAID;
            case PACKED -> OrderStatus.PROCESSING;
            case SHIPPED, IN_TRANSIT -> OrderStatus.SHIPPED;
            case DELIVERED -> OrderStatus.DELIVERED;
            case RETURNED -> null;
        };
        if (orderStatus != null) {
            jdbcTemplate.update(
                "UPDATE orders SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                orderStatus.name(), orderId);
        }
        if (request.status() != ShipmentStatus.PENDING) {
            jdbcTemplate.update(
                """
                INSERT INTO notifications (user_id, type, title, message, payload)
                VALUES (?, 'SHIPMENT_UPDATED', 'Shipping status updated', ?,
                        jsonb_build_object('orderId', ?, 'shipmentStatus', ?))
                """,
                order.get("buyerId"),
                "Your order is now " + request.status().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' '),
                orderId,
                request.status().name());
        }
        return get(authentication, orderId);
    }

    private void validateTransition(ShipmentStatus previous, ShipmentStatus next) {
        if (previous == null && next == ShipmentStatus.PENDING) {
            return;
        }
        boolean valid = switch (previous) {
            case PENDING -> next == ShipmentStatus.PACKED;
            case PACKED -> next == ShipmentStatus.SHIPPED;
            case SHIPPED -> next == ShipmentStatus.IN_TRANSIT || next == ShipmentStatus.DELIVERED
                || next == ShipmentStatus.RETURNED;
            case IN_TRANSIT -> next == ShipmentStatus.DELIVERED || next == ShipmentStatus.RETURNED;
            case DELIVERED -> next == ShipmentStatus.RETURNED;
            case RETURNED -> false;
            case null -> false;
        };
        if (!valid) {
            throw new IllegalArgumentException("Invalid shipment status transition");
        }
    }
}
