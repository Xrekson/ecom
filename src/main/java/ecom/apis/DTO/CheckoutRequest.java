package ecom.apis.DTO;

import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(@NotNull Long shippingAddressId) {}
