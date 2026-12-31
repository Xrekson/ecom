package ecom.apis.controller;

import ecom.apis.DTO.StartPaymentRequest;
import ecom.apis.security.CurrentUserService;
import ecom.apis.service.PaymentService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PaymentController {
    private final PaymentService paymentService;
    private final CurrentUserService currentUserService;

    public PaymentController(PaymentService paymentService, CurrentUserService currentUserService) {
        this.paymentService = paymentService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/api/v1/orders/{orderId}/payments/{provider}")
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

    @GetMapping("/api/v1/orders/{orderId}/payments")
    public List<Map<String, Object>> listPayments(Authentication authentication, @PathVariable long orderId) {
        return paymentService.listPayments(
            orderId,
            currentUserService.id(authentication),
            currentUserService.hasRole(authentication, "ADMIN"));
    }

    @PostMapping("/api/v1/payments/webhooks/{provider}")
    public ResponseEntity<Void> webhook(
        @PathVariable String provider,
        @RequestHeader HttpHeaders headers,
        @RequestBody String body
    ) {
        paymentService.processWebhook(provider, headers, body);
        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }
}
