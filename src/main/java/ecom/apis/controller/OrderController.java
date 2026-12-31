package ecom.apis.controller;

import ecom.apis.DTO.CheckoutRequest;
import ecom.apis.security.CurrentUserService;
import ecom.apis.service.OrderService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.core.Authentication;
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
    private final OrderService orderService;
    private final CurrentUserService currentUserService;

    public OrderController(OrderService orderService, CurrentUserService currentUserService) {
        this.orderService = orderService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> list(
        Authentication authentication,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return orderService.list(
            currentUserService.id(authentication),
            currentUserService.hasRole(authentication, "ADMIN"),
            page,
            size);
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(Authentication authentication, @PathVariable long id) {
        return orderService.get(
            id,
            currentUserService.id(authentication),
            currentUserService.hasRole(authentication, "ADMIN"));
    }

    @PostMapping("/{id}/checkout")
    public Map<String, Object> checkout(
        Authentication authentication,
        @PathVariable long id,
        @Valid @RequestBody CheckoutRequest request
    ) {
        return orderService.checkout(
            id,
            currentUserService.id(authentication),
            currentUserService.hasRole(authentication, "ADMIN"),
            request);
    }
}
