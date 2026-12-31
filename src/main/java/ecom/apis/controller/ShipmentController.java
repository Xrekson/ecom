package ecom.apis.controller;

import ecom.apis.DTO.ShipmentUpdateRequest;
import ecom.apis.security.CurrentUserService;
import ecom.apis.service.ShipmentService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders/{orderId}/shipment")
public class ShipmentController {
    private final ShipmentService shipmentService;
    private final CurrentUserService currentUserService;

    public ShipmentController(ShipmentService shipmentService, CurrentUserService currentUserService) {
        this.shipmentService = shipmentService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> get(Authentication authentication, @PathVariable long orderId) {
        return shipmentService.get(
            orderId,
            currentUserService.id(authentication),
            currentUserService.hasRole(authentication, "ADMIN"));
    }

    @PatchMapping
    public Map<String, Object> update(
        Authentication authentication,
        @PathVariable long orderId,
        @Valid @RequestBody ShipmentUpdateRequest request
    ) {
        currentUserService.requireRole(authentication, "SELLER");
        return shipmentService.update(
            orderId,
            currentUserService.id(authentication),
            currentUserService.hasRole(authentication, "ADMIN"),
            request);
    }
}
