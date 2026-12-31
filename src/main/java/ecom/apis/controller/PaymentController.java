package ecom.apis.controller;

import ecom.apis.DTO.StartPaymentRequest;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.security.CurrentUserService;
import ecom.apis.service.PaymentService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PaymentController {
    private final PaymentService paymentService;
    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;

    public PaymentController(
        PaymentService paymentService,
        JdbcTemplate jdbcTemplate,
        CurrentUserService currentUserService
    ) {
        this.paymentService = paymentService;
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/orders/{orderId}/payments/{provider}")
    public Map<String, Object> startPayment(
        Authentication authentication,
        @PathVariable long orderId,
        @PathVariable String provider,
        @Valid @RequestBody StartPaymentRequest request
    ) {
        return paymentService.startPayment(
            orderId,
            currentUserService.id(authentication),
            provider,
            request.requestId());
    }

    @GetMapping("/orders/{orderId}/payments")
    public List<Map<String, Object>> listPayments(Authentication authentication, @PathVariable long orderId) {
        long userId = currentUserService.id(authentication);
        Boolean canView = jdbcTemplate.queryForObject(
            """
            SELECT EXISTS (
                SELECT 1 FROM orders
                WHERE id = ? AND (buyer_id = ? OR seller_id = ? OR ? = TRUE)
            )
            """,
            Boolean.class,
            orderId, userId, userId, currentUserService.hasRole(authentication, "ADMIN"));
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

    @PostMapping("/payments/webhooks/{provider}")
    public ResponseEntity<Void> webhook(
        @PathVariable String provider,
        @RequestHeader HttpHeaders headers,
        @RequestBody String body
    ) {
        paymentService.processWebhook(provider, headers, body);
        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }
}
