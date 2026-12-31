package ecom.apis.DTO;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record StartPaymentRequest(@NotNull UUID requestId) {}
